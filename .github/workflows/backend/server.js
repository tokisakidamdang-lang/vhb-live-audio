const express = require('express');
const http = require('http');
const crypto = require('crypto');
const cors = require('cors');
const { Server } = require('socket.io');
const { AccessToken } = require('livekit-server-sdk');

const app = express();
app.use(cors());
app.use(express.json());

const server = http.createServer(app);
const io = new Server(server, { cors: { origin: '*' } });

// Dữ liệu lưu trên RAM (có sẵn tài khoản Admin mặc định)
const users = new Map([
  [
    'admin@gmail.com',
    {
      email: 'admin@gmail.com',
      password: 'admin123',
      name: 'Quản trị viên',
      faculty: 'Ban Quản trị',
      role: 'ADMIN',
      is_locked: false
    }
  ]
]);
const sessions = new Map(); // token -> email
const rooms = new Map();
const friendsMap = new Map(); // email -> Set<email>
const friendRequests = new Map(); // targetEmail -> Set<fromEmail>

const EMAIL_REGEX = /^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

function isValidEmail(email) {
  if (!email || typeof email !== 'string') return false;
  const trimmed = email.trim();
  if (trimmed.includes('..') || trimmed.includes(' ')) return false;
  return EMAIL_REGEX.test(trimmed);
}

function generateSessionToken(email) {
  const token = crypto.randomBytes(32).toString('hex');
  sessions.set(token, email);
  return token;
}

function generateInviteCode() {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let code = '';
  for (let i = 0; i < 6; i++) {
    code += chars[crypto.randomInt(0, chars.length)];
  }
  return code;
}

function getPublicRooms() {
  return Array.from(rooms.values())
    .filter((r) => !r.isPrivate)
    .map(({ inviteCode, ...publicRoom }) => publicRoom);
}

function requireAuth(req, res, next) {
  const authHeader = req.headers.authorization || '';
  const token = authHeader.startsWith('Bearer ') ? authHeader.slice(7).trim() : '';
  const email = token ? sessions.get(token) : null;
  if (!email || !users.has(email)) {
    return res.status(401).json({ error: 'Phiên đăng nhập không hợp lệ, vui lòng đăng nhập lại' });
  }
  const user = users.get(email);
  if (user.is_locked) {
    return res.status(403).json({ error: 'Tài khoản đã bị Admin khóa' });
  }
  req.user = user;
  next();
}

function requireAdmin(req, res, next) {
  if (req.user?.role !== 'ADMIN') {
    return res.status(403).json({ error: 'Không có quyền Admin' });
  }
  next();
}

function removeParticipantFromRoom(roomId, email) {
  const room = rooms.get(roomId);
  if (!room || !email) return;

  const beforeLen = room.participants.length;
  room.participants = room.participants.filter((p) => p.email !== email);
  if (room.participants.length === beforeLen) return;

  if (room.participants.length === 0 || room.hostEmail === email) {
    rooms.delete(room.id);
    io.to(room.id).emit('room:closed');
  } else {
    io.to(room.id).emit('room:participants', room.participants);
  }
  io.emit('rooms:updated', getPublicRooms());
}

async function createLiveKitToken(roomId, identity, name, canPublish) {
  const at = new AccessToken(
    process.env.LIVEKIT_API_KEY || 'devkey',
    process.env.LIVEKIT_API_SECRET || 'secret',
    { identity, name }
  );
  at.addGrant({ roomJoin: true, room: roomId, canPublish, canSubscribe: true });
  return await at.toJwt();
}

// 1. Đăng ký tài khoản mới
app.post('/api/auth/register', (req, res) => {
  const { email, password, name, faculty } = req.body || {};
  if (!isValidEmail(email)) return res.status(400).json({ error: 'Email không hợp lệ' });
  if (!password || typeof password !== 'string' || password.trim().length < 6) {
    return res.status(400).json({ error: 'Mật khẩu phải từ 6 ký tự trở lên' });
  }
  const key = email.trim().toLowerCase();
  if (users.has(key)) return res.status(409).json({ error: 'Email này đã được đăng ký' });

  const cleanName = ((name && name.trim()) || key.split('@')[0]).slice(0, 50);
  const cleanFaculty = ((faculty && faculty.trim()) || 'Sinh viên VHB').slice(0, 80);

  const user = {
    email: key,
    password,
    name: cleanName,
    faculty: cleanFaculty,
    role: 'USER',
    is_locked: false
  };
  users.set(key, user);
  const token = generateSessionToken(key);
  res.status(201).json({
    email: user.email,
    name: user.name,
    faculty: user.faculty,
    role: user.role,
    token
  });
});

// 2. Đăng nhập
app.post('/api/auth/login', (req, res) => {
  const { email, password } = req.body || {};
  if (!email || !password) return res.status(400).json({ error: 'Vui lòng nhập đủ email và mật khẩu' });
  const key = email.trim().toLowerCase();
  const user = users.get(key);

  if (!user || user.password !== password) {
    return res.status(401).json({ error: 'Sai email hoặc mật khẩu' });
  }
  if (user.is_locked) return res.status(403).json({ error: 'Tài khoản đã bị Admin khóa' });

  const token = generateSessionToken(key);
  res.json({
    email: user.email,
    name: user.name,
    faculty: user.faculty || 'Sinh viên VHB',
    role: user.role,
    token
  });
});

// 2b. Cập nhật hồ sơ cá nhân (lỗi 6)
app.put('/api/profile', requireAuth, (req, res) => {
  const { name, faculty } = req.body || {};
  if (!name || !name.trim()) return res.status(400).json({ error: 'Vui lòng nhập tên hiển thị' });
  if (!faculty || !faculty.trim()) return res.status(400).json({ error: 'Vui lòng nhập tên Khoa' });

  req.user.name = name.trim().slice(0, 50);
  req.user.faculty = faculty.trim().slice(0, 80);
  res.json({
    email: req.user.email,
    name: req.user.name,
    faculty: req.user.faculty,
    role: req.user.role
  });
});

// 2c. Bạn bè cùng trường (lỗi 5)
app.get('/api/friends', requireAuth, (req, res) => {
  const me = req.user.email;
  const myFriends = friendsMap.get(me) || new Set();
  const incomingSet = friendRequests.get(me) || new Set();

  const toPublicUser = (u) => ({
    email: u.email,
    name: u.name,
    faculty: u.faculty || 'Sinh viên VHB'
  });

  const friends = Array.from(myFriends)
    .map((e) => users.get(e))
    .filter(Boolean)
    .map(toPublicUser);

  const incoming = Array.from(incomingSet)
    .map((e) => users.get(e))
    .filter(Boolean)
    .map(toPublicUser);

  const suggestions = Array.from(users.values())
    .filter((u) => u.email !== me && !myFriends.has(u.email) && !incomingSet.has(u.email) && !u.is_locked)
    .map((u) => ({
      ...toPublicUser(u),
      sent: (friendRequests.get(u.email) || new Set()).has(me)
    }));

  res.json({ friends, incoming, suggestions });
});

app.post('/api/friends/request', requireAuth, (req, res) => {
  const me = req.user.email;
  const targetEmail = (req.body?.targetEmail || '').trim().toLowerCase();
  if (!targetEmail || targetEmail === me || !users.has(targetEmail)) {
    return res.status(404).json({ error: 'Không tìm thấy người dùng' });
  }
  const myFriends = friendsMap.get(me) || new Set();
  if (myFriends.has(targetEmail)) return res.json({ ok: true });

  if (!friendRequests.has(targetEmail)) friendRequests.set(targetEmail, new Set());
  friendRequests.get(targetEmail).add(me);
  res.json({ ok: true });
});

app.post('/api/friends/accept', requireAuth, (req, res) => {
  const me = req.user.email;
  const fromEmail = (req.body?.fromEmail || '').trim().toLowerCase();
  const incoming = friendRequests.get(me);
  if (!incoming || !incoming.has(fromEmail)) {
    return res.status(404).json({ error: 'Không tìm thấy lời mời kết bạn' });
  }
  incoming.delete(fromEmail);
  if (!friendsMap.has(me)) friendsMap.set(me, new Set());
  if (!friendsMap.has(fromEmail)) friendsMap.set(fromEmail, new Set());
  friendsMap.get(me).add(fromEmail);
  friendsMap.get(fromEmail).add(me);
  res.json({ ok: true });
});

app.post('/api/friends/reject', requireAuth, (req, res) => {
  const me = req.user.email;
  const fromEmail = (req.body?.fromEmail || '').trim().toLowerCase();
  const incoming = friendRequests.get(me);
  if (incoming) incoming.delete(fromEmail);
  res.json({ ok: true });
});

// 3. Admin lấy danh sách toàn bộ user (xác thực qua Bearer Token)
app.get('/api/admin/users', requireAuth, requireAdmin, (req, res) => {
  const list = Array.from(users.values()).map(({ email, name, faculty, role, is_locked }) => ({
    email,
    name,
    faculty: faculty || 'Sinh viên VHB',
    role,
    is_locked
  }));
  res.json(list);
});

// 4. Admin khóa / mở khóa tài khoản (xác thực qua Bearer Token)
app.post('/api/admin/lock', requireAuth, requireAdmin, (req, res) => {
  const { targetEmail, lock } = req.body || {};
  const target = users.get((targetEmail || '').trim().toLowerCase());
  if (!target) return res.status(404).json({ error: 'Không tìm thấy user' });
  if (target.role === 'ADMIN') return res.status(400).json({ error: 'Không thể khóa tài khoản Admin' });

  target.is_locked = lock !== undefined ? !!lock : true;
  if (target.is_locked) {
    for (const [tok, em] of sessions.entries()) {
      if (em === target.email) sessions.delete(tok);
    }
    io.emit('user:locked', { email: target.email });
  }
  res.json({ ok: true, is_locked: target.is_locked });
});

// 5. Lấy danh sách phòng công khai đang mở (ẩn phòng riêng tư - lỗi 2a)
app.get('/api/rooms', (req, res) => {
  res.json(getPublicRooms());
});

// 6. Tạo phòng mới (Host -> canPublish = true)
app.post('/api/rooms', requireAuth, async (req, res) => {
  const { name, topic, isPrivate } = req.body || {};
  if (!name || typeof name !== 'string' || name.trim().length < 3) {
    return res.status(400).json({ error: 'Tên phòng phải từ 3 đến 50 ký tự' });
  }
  const hostEmail = req.user.email;
  const hostName = req.user.name;
  const id = 'room_' + Date.now();
  const room = {
    id,
    name: name.trim().slice(0, 50),
    topic: (topic && topic.trim()) || 'Học tập',
    hostEmail,
    isPrivate: !!isPrivate,
    inviteCode: isPrivate ? generateInviteCode() : '',
    participants: [{ email: hostEmail, name: hostName, role: 'HOST' }]
  };
  rooms.set(id, room);

  const token = await createLiveKitToken(id, hostEmail, hostName, true);
  io.emit('rooms:updated', getPublicRooms());
  res.status(201).json({ room, livekitUrl: process.env.LIVEKIT_URL || '', token });
});

// 7a. Vào phòng riêng tư bằng mã mời 6 ký tự (xác thực trên server - lỗi C02-C05)
app.post('/api/rooms/join-by-code', requireAuth, async (req, res) => {
  const code = (req.body?.code || '').trim().toUpperCase();
  if (!/^[A-Z0-9]{6}$/.test(code)) {
    return res.status(400).json({ error: 'Mã mời phải gồm đúng 6 ký tự chữ hoặc số' });
  }
  const room = Array.from(rooms.values()).find(
    (r) => r.isPrivate && r.inviteCode && r.inviteCode.toUpperCase() === code
  );
  if (!room) {
    return res.status(404).json({ error: 'Mã mời không đúng hoặc phòng đã đóng' });
  }
  if (room.participants.length >= 50) {
    return res.status(409).json({ error: 'Phòng đã đầy 50/50' });
  }

  const email = req.user.email;
  const name = req.user.name;
  let participant = room.participants.find((p) => p.email === email);
  if (!participant) {
    participant = { email, name, role: 'LISTENER' };
    room.participants.push(participant);
  }
  const canPublish = participant.role !== 'LISTENER';
  const token = await createLiveKitToken(room.id, email, name, canPublish);
  io.to(room.id).emit('room:participants', room.participants);
  res.json({ room, livekitUrl: process.env.LIVEKIT_URL || '', token });
});

// 7b. Vào phòng công khai (Listener -> canPublish = false)
app.post('/api/rooms/:id/join', requireAuth, async (req, res) => {
  const room = rooms.get(req.params.id);
  if (!room) return res.status(404).json({ error: 'Phòng không tồn tại' });
  if (room.isPrivate) {
    const code = (req.body?.inviteCode || '').trim().toUpperCase();
    if (!code || code !== room.inviteCode.toUpperCase()) {
      return res.status(403).json({ error: 'Phòng riêng tư yêu cầu mã mời hợp lệ' });
    }
  }
  if (room.participants.length >= 50) return res.status(409).json({ error: 'Phòng đã đầy 50/50' });

  const email = req.user.email;
  const name = req.user.name;
  let participant = room.participants.find((p) => p.email === email);
  if (!participant) {
    participant = { email, name, role: 'LISTENER' };
    room.participants.push(participant);
  }
  const canPublish = participant.role !== 'LISTENER';
  const token = await createLiveKitToken(room.id, email, name, canPublish);
  io.to(room.id).emit('room:participants', room.participants);
  io.emit('rooms:updated', getPublicRooms());
  res.json({ room, livekitUrl: process.env.LIVEKIT_URL || '', token });
});

// 8. Rời phòng (tự xóa phòng nếu Host thoát hoặc phòng trống)
app.post('/api/rooms/:id/leave', requireAuth, (req, res) => {
  removeParticipantFromRoom(req.params.id, req.user.email);
  res.json({ ok: true });
});

// 9. Host duyệt quyền nói (SPEAKER) hoặc thu hồi mic (LISTENER)
app.post('/api/rooms/:id/role', requireAuth, async (req, res) => {
  const room = rooms.get(req.params.id);
  if (!room) return res.status(404).json({ error: 'Phòng không tồn tại' });

  if (room.hostEmail !== req.user.email) {
    return res.status(403).json({ error: 'Chỉ Host mới có quyền duyệt mic' });
  }

  const { targetEmail, role } = req.body || {};
  const target = room.participants.find((p) => p.email === targetEmail);
  if (!target) return res.status(404).json({ error: 'Không tìm thấy người này trong phòng' });

  target.role = role === 'SPEAKER' ? 'SPEAKER' : 'LISTENER';
  const newToken = await createLiveKitToken(room.id, target.email, target.name, target.role === 'SPEAKER');

  io.to(room.id).emit('room:participants', room.participants);
  io.to(room.id).emit('room:role_updated', { email: target.email, role: target.role, token: newToken });
  res.json({ ok: true, participant: target });
});

io.on('connection', (socket) => {
  socket.on('room:join_ws', (payload) => {
    const roomId = typeof payload === 'string' ? payload : payload?.roomId;
    const email = typeof payload === 'object' ? payload?.email : null;
    if (!roomId) return;

    socket.data.roomId = roomId;
    if (email) socket.data.email = email;
    socket.join(roomId);

    const room = rooms.get(roomId);
    if (room) socket.emit('room:participants', room.participants);
  });

  socket.on('chat:send', ({ roomId, sender, text }) => {
    if (text && text.length <= 300) {
      io.to(roomId).emit('chat:new_message', { sender, text, time: Date.now() });
    }
  });

  // Tự động xóa người dùng khỏi phòng khi tắt app / mất kết nối (lỗi 1, 4)
  socket.on('disconnect', () => {
    const { roomId, email } = socket.data || {};
    if (roomId && email) {
      removeParticipantFromRoom(roomId, email);
    }
  });
});

const PORT = process.env.PORT || 3000;
server.listen(PORT, () => console.log(`Server chạy tại cổng ${PORT}`));
