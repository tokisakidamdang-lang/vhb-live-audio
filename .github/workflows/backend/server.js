const express = require('express');
const http = require('http');
const cors = require('cors');
const { Server } = require('socket.io');
const { AccessToken } = require('livekit-server-sdk');

const app = express();
app.use(cors());
app.use(express.json());

const server = http.createServer(app);
const io = new Server(server, { cors: { origin: '*' } });

// Dữ liệu tạm trên RAM (chạy thử nhiều máy ngay)
const users = new Map([
  ['admin@vhb.edu.vn', { email: 'admin@vhb.edu.vn', name: 'Quản trị viên', role: 'ADMIN', locked: false }]
]);
const rooms = new Map(); // roomId -> { id, name, topic, hostEmail, isPrivate, inviteCode, participants: [] }

async function createLiveKitToken(roomId, identity, name, canPublish) {
  const at = new AccessToken(
    process.env.LIVEKIT_API_KEY,
    process.env.LIVEKIT_API_SECRET,
    { identity, name }
  );
  at.addGrant({ roomJoin: true, room: roomId, canPublish, canSubscribe: true });
  return await at.toJwt();
}

// 1. Đăng nhập / tự tạo user nếu chưa có
app.post('/api/auth/login', (req, res) => {
  const { email, name } = req.body;
  if (!email) return res.status(400).json({ error: 'Thiếu email' });
  let user = users.get(email);
  if (!user) {
    user = { email, name: name || email.split('@')[0], role: 'STUDENT', locked: false };
    users.set(email, user);
  }
  if (user.locked) return res.status(403).json({ error: 'Tài khoản đã bị Admin khóa' });
  res.json(user);
});

// 2. Admin khóa tài khoản
app.post('/api/admin/lock', (req, res) => {
  const { adminEmail, targetEmail } = req.body;
  if (users.get(adminEmail)?.role !== 'ADMIN') return res.status(403).json({ error: 'Không có quyền Admin' });
  const target = users.get(targetEmail);
  if (!target) return res.status(404).json({ error: 'Không tìm thấy user' });
  target.locked = true;
  io.emit('user:locked', { email: targetEmail });
  res.json({ ok: true, message: `Đã khóa ${targetEmail}` });
});

// 3. Lấy danh sách phòng đang mở
app.get('/api/rooms', (req, res) => {
  res.json(Array.from(rooms.values()));
});

// 4. Tạo phòng mới (Host -> canPublish = true)
app.post('/api/rooms', async (req, res) => {
  const { name, topic, hostEmail, hostName, isPrivate } = req.body;
  const id = 'room_' + Date.now();
  const room = {
    id,
    name,
    topic: topic || 'Học tập',
    hostEmail,
    isPrivate: !!isPrivate,
    inviteCode: isPrivate ? Math.random().toString(36).substring(2, 8).toUpperCase() : '',
    participants: [{ email: hostEmail, name: hostName, role: 'HOST' }]
  };
  rooms.set(id, room);

  const token = await createLiveKitToken(id, hostEmail, hostName, true);
  io.emit('rooms:updated', Array.from(rooms.values()));
  res.status(201).json({ room, livekitUrl: process.env.LIVEKIT_URL, token });
});

// 5. Vào phòng (Listener -> canPublish = false)
app.post('/api/rooms/:id/join', async (req, res) => {
  const room = rooms.get(req.params.id);
  if (!room) return res.status(404).json({ error: 'Phòng không tồn tại' });
  if (room.participants.length >= 50) return res.status(409).json({ error: 'Phòng đã đầy 50/50' });

  const { email, name } = req.body;
  let participant = room.participants.find(p => p.email === email);
  if (!participant) {
    participant = { email, name, role: 'LISTENER' };
    room.participants.push(participant);
  }
  const canPublish = participant.role !== 'LISTENER';
  const token = await createLiveKitToken(room.id, email, name, canPublish);
  io.to(room.id).emit('room:participants', room.participants);
  io.emit('rooms:updated', Array.from(rooms.values()));
  res.json({ room, livekitUrl: process.env.LIVEKIT_URL, token });
});

// Rời phòng (tự xóa phòng nếu Host thoát hoặc phòng trống)
app.post('/api/rooms/:id/leave', (req, res) => {
  const room = rooms.get(req.params.id);
  if (!room) return res.json({ ok: true });

  const { email } = req.body;
  room.participants = room.participants.filter(p => p.email !== email);

  if (room.participants.length === 0 || room.hostEmail === email) {
    rooms.delete(room.id);
    io.to(room.id).emit('room:closed');
  } else {
    io.to(room.id).emit('room:participants', room.participants);
  }
  io.emit('rooms:updated', Array.from(rooms.values()));
  res.json({ ok: true });
});

// Host duyệt quyền nói (SPEAKER) hoặc thu hồi mic (LISTENER)
app.post('/api/rooms/:id/role', async (req, res) => {
  const room = rooms.get(req.params.id);
  if (!room) return res.status(404).json({ error: 'Phòng không tồn tại' });

  const { hostEmail, targetEmail, role } = req.body; // role: 'SPEAKER' hoặc 'LISTENER'
  if (room.hostEmail !== hostEmail) return res.status(403).json({ error: 'Chỉ Host mới có quyền duyệt mic' });

  const target = room.participants.find(p => p.email === targetEmail);
  if (!target) return res.status(404).json({ error: 'Không tìm thấy người này trong phòng' });

  target.role = role === 'SPEAKER' ? 'SPEAKER' : 'LISTENER';
  const newToken = await createLiveKitToken(room.id, target.email, target.name, target.role === 'SPEAKER');

  io.to(room.id).emit('room:participants', room.participants);
  io.to(room.id).emit('room:role_updated', { email: target.email, role: target.role, token: newToken });
  res.json({ ok: true, participant: target });
});

io.on('connection', (socket) => {
  socket.on('room:join_ws', (roomId) => {
    socket.join(roomId);
    const room = rooms.get(roomId);
    if (room) socket.emit('room:participants', room.participants);
  });
  socket.on('chat:send', ({ roomId, sender, text }) => {
    if (text && text.length <= 300) {
      io.to(roomId).emit('chat:new_message', { sender, text, time: Date.now() });
    }
  });
});

const PORT = process.env.PORT || 3000;
initDB()
  .then(() => server.listen(PORT, () => console.log(`Server chạy tại cổng ${PORT}`)))
  .catch((err) => {
    console.error('Lỗi khởi tạo DB:', err);
    process.exit(1);
  });
});

const PORT = process.env.PORT || 3000;
server.listen(PORT, () => console.log(`Server chạy tại cổng ${PORT}`));
