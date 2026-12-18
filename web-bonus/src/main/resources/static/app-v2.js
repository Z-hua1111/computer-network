/* index-v2 专用脚本：接后端真实接口，界面为三视图线框风格 */
const $ = (id) => document.getElementById(id);
let currentRole = null;
let kbCache = [];
let records = [];
let askCount = 0;
let myFeedback = [];

function esc(text) {
    const div = document.createElement('div');
    div.textContent = text == null ? '' : String(text);
    return div.innerHTML;
}
async function call(path, body) {
    const options = body === undefined
        ? { method: 'GET' }
        : { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) };
    const response = await fetch(path, options);
    return response.text();
}
function nowTime() {
    return new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false });
}
function termTime() {
    return new Date().toLocaleTimeString('zh-CN', { hour12: false });
}

/* ---------- 交互增强：点击涟漪 ---------- */
function bindRipple() {
    document.querySelectorAll('button').forEach((btn) => {
        if (btn.dataset.rippleBound) return;
        btn.dataset.rippleBound = '1';
        btn.classList.add('ripple');
        btn.addEventListener('pointerdown', (e) => {
            const rect = btn.getBoundingClientRect();
            const size = Math.max(rect.width, rect.height);
            const ink = document.createElement('span');
            ink.className = 'ink';
            ink.style.width = ink.style.height = size + 'px';
            ink.style.left = (e.clientX - rect.left - size / 2) + 'px';
            ink.style.top = (e.clientY - rect.top - size / 2) + 'px';
            btn.appendChild(ink);
            setTimeout(() => ink.remove(), 620);
        });
    });
}
bindRipple();

/** 打字机：把 text 逐字写入 el，返回 Promise */
function typeText(el, text, speed) {
    return new Promise((resolve) => {
        let i = 0;
        const step = speed || 18;
        (function tick() {
            i++;
            el.textContent = text.slice(0, i);
            if (i < text.length) setTimeout(tick, step);
            else resolve();
        })();
    });
}

/** 数字滚动动画 */
function countTo(el, target) {
    const from = Number(el.textContent) || 0;
    if (from === target) return;
    const dur = 500, start = performance.now();
    (function frame(now) {
        const p = Math.min(1, (now - start) / dur);
        const ease = 1 - Math.pow(1 - p, 3);
        el.textContent = Math.round(from + (target - from) * ease);
        if (p < 1) requestAnimationFrame(frame);
    })(start);
}

/** smooth 滚动到底 */
function scrollBottom(el) {
    el.scrollTo({ top: el.scrollHeight, behavior: 'smooth' });
}
/** 协议原文只写入隐藏节点 */
function log(text) {
    const line = document.createElement('div');
    line.textContent = '[' + termTime() + '] ' + text;
    $('log').prepend(line);
}
/** 终端系统日志：彩色分级输出 */
function term(level, text) {
    const box = $('terminalBody');
    if (!box) return; // 日志框已从界面移除，日志仅写入隐藏节点
    const cls = level === 'WARN' ? 't-warn' : level === 'ERR' ? 't-err' : 't-info';
    const line = document.createElement('div');
    line.innerHTML = '<span class="t-time">' + termTime() + '</span> <span class="' + cls + '">[' + level + ']</span> ' + esc(text);
    box.appendChild(line);
    box.scrollTop = box.scrollHeight;
}

/* ---------- 启动 ---------- */
(async function init() {
    try {
        const response = await fetch('/api/session');
        const data = await response.json();
        $('banner').textContent = data.ok ? (data.banner || '服务已连接') : ('服务未就绪：' + (data.banner || ''));
        term('INFO', '系统就绪，已连接课程知识库服务');
    } catch (e) {
        $('banner').textContent = '无法连接网页网关：' + e.message;
        term('ERR', '无法连接网页网关：' + e.message);
    }
})();

/* ---------- 登录：自定义角色下拉 ---------- */
function setRole(value, label) {
    $('role').value = value;
    $('roleLabel').textContent = label || (value === 'teacher' ? '教师 teacher' : '学生 student');
    document.querySelectorAll('.role-option').forEach((o) => o.classList.toggle('active', o.dataset.value === value));
}
function closeRoleMenu() {
    $('roleMenu').classList.remove('open');
    $('roleTrigger').classList.remove('open');
}
$('roleTrigger').onclick = (e) => {
    e.stopPropagation();
    const willOpen = !$('roleMenu').classList.contains('open');
    $('roleMenu').classList.toggle('open', willOpen);
    $('roleTrigger').classList.toggle('open', willOpen);
};
document.querySelectorAll('.role-option').forEach((opt) => {
    opt.onclick = (e) => {
        e.stopPropagation();
        setRole(opt.dataset.value, opt.querySelector('span').textContent);
        closeRoleMenu();
    };
});
document.addEventListener('click', () => closeRoleMenu());

document.querySelectorAll('.demo-pill').forEach((pill) => {
    pill.onclick = () => {
        setRole(pill.dataset.role);
        $('username').value = pill.dataset.user;
        $('password').value = pill.dataset.pass;
        pill.classList.remove('filled');
        void pill.offsetWidth; // 触发重绘以便重放动画
        pill.classList.add('filled');
        $('loginBtn').focus();
    };
});

$('loginBtn').onclick = async () => {
    const role = $('role').value;
    const username = $('username').value.trim();
    const password = $('password').value;
    $('loginMsg').textContent = '';
    if (!username || !password) { $('loginMsg').textContent = '用户名和密码不能为空'; return; }
    try {
        const resp = await call('/api/login', { role, username, password });
        log('LOGIN → ' + resp);
        if (!resp.startsWith('OK|')) {
            $('loginMsg').textContent = resp.replace(/^ERR\|/, '');
            if (resp.indexOf('登录失败次数') >= 0) $('loginBtn').disabled = true;
            return;
        }
        currentRole = role;
        /* 网址保留当前端标识：?role=teacher / ?role=student（不刷新页面） */
        const landing = new URL(location.href);
        landing.searchParams.delete('as');
        landing.searchParams.set('role', role);
        history.replaceState(null, '', landing);
        const isTeacher = role === 'teacher';
        $('loginCard').classList.add('hidden');
        $('main').classList.remove('hidden');
        $('who').textContent = (isTeacher ? '教师' : '学生') + ' · ' + username;

        /* 角色化界面：两种角色登录后第一眼就不同 */
        const badge = $('roleBadge');
        badge.textContent = isTeacher ? '教师端' : '学生端';
        badge.className = 'role-badge ' + (isTeacher ? 'teacher' : 'student');
        $('recordNavLabel').textContent = isTeacher ? '工作台' : '反馈';
        $('recordNav').title = isTeacher ? '工作台' : '学习反馈';
        $('studentFeedback').classList.toggle('hidden', isTeacher);
        $('teacherBoard').classList.toggle('hidden', !isTeacher);
        $('teacherAskNote').classList.toggle('hidden', !isTeacher);
        $('quickFeedback').classList.toggle('hidden', isTeacher);
        document.querySelectorAll('.teacher-only').forEach((el) => el.classList.toggle('hidden', !isTeacher));
        $('addToggle').classList.toggle('hidden', !isTeacher);

        records = [];
        askCount = 0;
        myFeedback = [];
        renderRecords();
        renderMyFeedback();
        term('INFO', '用户 ' + username + ' 登录成功（' + role + '）');
        switchView(isTeacher ? 'record' : 'ask');
        loadKb();
    } catch (e) {
        $('loginMsg').textContent = '网络异常：' + e.message;
    }
};

/* ---------- 视图切换 ---------- */
function switchView(view) {
    document.querySelectorAll('.view').forEach((v) => v.classList.toggle('active', v.id === 'view-' + view));
    document.querySelectorAll('.rail-item[data-view]').forEach((b) => b.classList.toggle('active', b.dataset.view === view));
    const titles = currentRole === 'teacher'
        ? { ask: ['答疑 · 越权演示', '教师无提问权限，可在此验证系统拦截'], kb: ['知识库管理', '浏览词条，补充或更新知识点'], record: ['教学工作台', '高频难点 Top3 与待补充问题'] }
        : { ask: ['答疑', '输入关键词，从课程知识库找答案'], kb: ['知识库', '课程知识点一览，点击卡片即可提问'], record: ['学习反馈', '提交难点，查看自己的提问记录'] };
    $('viewTitle').textContent = titles[view][0];
    $('viewSub').textContent = titles[view][1];
    if (view === 'kb') loadKb();
    if (view === 'record') loadRecordData();
}
document.querySelectorAll('.rail-item[data-view]').forEach((b) => { b.onclick = () => switchView(b.dataset.view); });

/* ---------- 答疑 ---------- */
function addMessage(role, html, typing) {
    const wrap = document.createElement('div');
    wrap.className = 'msg ' + role + ' ' + (role === 'ai' ? 'enter-ai' : 'enter-user');
    const avatar = document.createElement('div');
    avatar.className = 'avatar ' + role;
    avatar.textContent = role === 'ai' ? 'AI' : '我';
    const body = document.createElement('div');
    body.className = 'msg-body';
    body.innerHTML =
        '<div class="msg-meta">' + (role === 'ai' ? '智能助手' : '你') + ' <span>' + nowTime() + '</span></div>' +
        '<div class="bubble">' + html + '</div>';
    wrap.appendChild(avatar);
    wrap.appendChild(body);
    $('chatStream').appendChild(wrap);
    scrollBottom($('chatStream'));
    // 打字机：对 .ans 段落逐字显示
    if (typing) {
        const ansEl = wrap.querySelector('.ans');
        if (ansEl) {
            const full = ansEl.textContent;
            ansEl.textContent = '';
            const caret = document.createElement('span');
            caret.className = 'typing-caret';
            ansEl.appendChild(caret);
            typeText(ansEl, full, 14).then(() => caret.remove());
        }
    }
    return wrap;
}

/** 匹配中的过渡气泡，返回可移除的节点 */
function addThinking() {
    const wrap = document.createElement('div');
    wrap.className = 'msg ai enter-ai thinking';
    wrap.innerHTML =
        '<div class="avatar ai">AI</div>' +
        '<div class="msg-body"><div class="msg-meta">智能助手 <span>' + nowTime() + '</span></div>' +
        '<div class="bubble"><span class="think-dots"><i></i><i></i><i></i></span></div></div>';
    $('chatStream').appendChild(wrap);
    scrollBottom($('chatStream'));
    return wrap;
}

async function ask(keyword) {
    keyword = (keyword || '').trim();
    if (!keyword) return;
    addMessage('user', esc(keyword));
    $('askInput').value = '';
    $('askBtn').disabled = true;
    const thinking = addThinking();
    const wait = new Promise((r) => setTimeout(r, 420)); // 至少展示 420ms，过渡更自然
    try {
        const [resp] = await Promise.all([call('/api/ask', { keyword }), wait]);
        log('ASK → ' + resp);
        thinking.remove();
        const parts = resp.split('|');
        if (parts[0] === 'OK') {
            addMessage('ai',
                '<div class="pt">' + esc(parts[1] || '知识点') + '</div>' +
                '<p class="ans">' + esc(parts[2] || '') + '</p>' +
                '<p class="adv">延伸学习建议：' + esc(parts[3] || '暂无') + '</p>', true);
            records.unshift({ q: keyword, a: parts[2] || '', hit: true, time: nowTime() });
            term('INFO', '提问「' + keyword + '」命中知识库：' + (parts[1] || ''));
        } else if (parts[0] === 'ERR') {
            /* 越权 / 格式错误：展示服务端真实返回的 ERR 提示，不写入提问记录 */
            const msg = parts.slice(1).join('|') || '操作失败';
            addMessage('ai', '<p class="ans deny"><b>操作被拒绝</b><br>' + esc(msg) + '</p>');
            term('ERR', '操作被拒绝：' + msg);
        } else {
            const msg = parts.slice(1).join('|') || '已记录，等待教师补充';
            addMessage('ai', '<p class="ans miss">' + esc(msg) + '</p>', true);
            records.unshift({ q: keyword, a: msg, hit: false, time: nowTime() });
            term('WARN', '提问「' + keyword + '」未命中，已写入待补充');
        }
        askCount++;
        renderRecords();
    } catch (e) {
        thinking.remove();
        addMessage('ai', '<p class="ans miss">网络异常：' + esc(e.message) + '</p>');
        term('ERR', '提问网络异常：' + e.message);
    } finally {
        $('askBtn').disabled = false;
        $('askInput').focus();
    }
}
$('askForm').onsubmit = (e) => { e.preventDefault(); ask($('askInput').value); };

/* ---------- 提交学习难点（学生端核心功能之一） ---------- */
$('quickFeedback').onclick = () => switchView('record');
$('feedbackForm').onsubmit = async (e) => {
    e.preventDefault();
    if (currentRole !== 'student') {
        $('feedbackNote').className = 'fb-note err';
        $('feedbackNote').textContent = '越权：只有学生可以提交难点';
        return;
    }
    const keyword = $('feedbackKeyword').value.trim();
    if (!keyword) { $('feedbackNote').className = 'fb-note err'; $('feedbackNote').textContent = '请输入关键词'; return; }
    $('feedbackBtn').disabled = true;
    $('feedbackNote').className = 'fb-note';
    $('feedbackNote').textContent = '提交中…';
    try {
        const resp = await call('/api/feedback', { keyword });
        log('FEEDBACK → ' + resp);
        if (resp.startsWith('OK|')) {
            const hit = myFeedback.find((f) => f.k === keyword);
            if (hit) hit.n++;
            else myFeedback.unshift({ k: keyword, n: 1, time: nowTime() });
            $('feedbackNote').className = 'fb-note ok';
            $('feedbackNote').textContent = '已收到「' + keyword + '」，感谢你的反馈';
            $('feedbackKeyword').value = '';
            term('INFO', '提交难点「' + keyword + '」成功，已累计次数');
            renderMyFeedback();
        } else {
            const msg = resp.replace(/^ERR\|/, '');
            $('feedbackNote').className = 'fb-note err';
            $('feedbackNote').textContent = msg;
            term('ERR', '提交难点失败：' + msg);
        }
    } catch (err) {
        $('feedbackNote').className = 'fb-note err';
        $('feedbackNote').textContent = '网络异常：' + err.message;
    } finally {
        $('feedbackBtn').disabled = false;
    }
};
function renderMyFeedback() {
    $('fbCount').textContent = myFeedback.length;
    if (!myFeedback.length) {
        $('myFeedbackList').innerHTML = '<div class="empty">还没有提交记录，在上方输入一个关键词试试。</div>';
        return;
    }
    $('myFeedbackList').innerHTML = myFeedback.map((f) =>
        '<div class="record-item"><div class="record-ico">?</div>' +
        '<div class="record-main"><div class="record-q">' + esc(f.k) + '</div>' +
        '<div class="record-a">提交后进入教师端「待补充 / 高频难点」统计</div></div>' +
        '<div class="record-side"><span class="badge pending">' + f.n + ' 次</span>' +
        '<span class="record-time">' + esc(f.time) + '</span></div></div>').join('');
}

/* ---------- 知识库 ---------- */
async function loadKb() {
    try {
        const resp = await call('/api/kb');
        log('KB → ' + resp);
        const text = resp.startsWith('OK|') ? resp.slice(3) : '';
        kbCache = text.split(';;').filter(Boolean).map((row) => {
            const f = row.split('@@');
            return { keyword: f[0] || '', answer: f[1] || '', advice: f[2] || '' };
        });
        countTo($('kbCount'), kbCache.length);
        countTo($('mKb'), kbCache.length);
        $('kbCount').classList.remove('count-flash');
        void $('kbCount').offsetWidth;
        $('kbCount').classList.add('count-flash');
        renderKb();
    } catch (e) {
        $('kbGrid').innerHTML = '<div class="empty">加载失败：' + esc(e.message) + '</div>';
    }
}
function renderKb() {
    const kw = ($('kbSearch').value || '').trim().toLowerCase();
    const rows = kbCache.filter((i) => !kw || (i.keyword || '').toLowerCase().includes(kw));
    if (!rows.length) { $('kbGrid').innerHTML = '<div class="empty">没有匹配的词条</div>'; return; }
    $('kbGrid').innerHTML = rows.map((it, i) =>
        '<div class="kb-card" data-kw="' + esc(it.keyword) + '" style="animation-delay:' + (i * 45) + 'ms">' +
        '<div class="kb-card-top"><span class="kb-num">' + String(i + 1).padStart(2, '0') + '</span>' +
        '<span class="kb-tag">知识点</span></div>' +
        '<h3>' + esc(it.keyword) + '</h3>' +
        '<p>' + esc(it.answer) + '</p>' +
        (it.advice ? '<p class="kb-adv">建议：' + esc(it.advice) + '</p>' : '') +
        '</div>').join('');
    document.querySelectorAll('#kbGrid .kb-card').forEach((card) => {
        card.onclick = () => {
            if (currentRole !== 'student') return;
            switchView('ask');
            ask(card.dataset.kw);
        };
    });
}
$('kbSearch').oninput = renderKb;
$('addToggle').onclick = () => $('addPanel').classList.toggle('hidden');
$('addBtn').onclick = async () => {
    const keyword = $('addKeyword').value.trim();
    const answer = $('addAnswer').value.trim();
    const advice = $('addAdvice').value.trim();
    if (!keyword || !answer) { $('addNote').textContent = '关键词和解答不能为空'; return; }
    try {
        const resp = await call('/api/add', { keyword, answer, advice });
        log('ADD → ' + resp);
        if (resp.startsWith('OK|')) {
            $('addNote').textContent = '已入库，学生下次提问即可命中';
            term('INFO', '教师补充知识库词条：' + keyword);
            $('addKeyword').value = ''; $('addAnswer').value = ''; $('addAdvice').value = '';
            loadKb();
        } else {
            $('addNote').textContent = resp.replace(/^ERR\|/, '');
        }
    } catch (e) { $('addNote').textContent = '网络异常：' + e.message; }
};

/* ---------- 记录 ---------- */
document.querySelectorAll('.tab').forEach((tab) => {
    tab.onclick = () => {
        document.querySelectorAll('.tab').forEach((t) => t.classList.toggle('active', t === tab));
        document.querySelectorAll('.tab-pane').forEach((p) => p.classList.toggle('active', p.id === 'tab-' + tab.dataset.tab));
        if (tab.dataset.tab === 'top') loadTop();
        if (tab.dataset.tab === 'pending') loadPending();
    };
});
function renderRecords() {
    $('qaCount').textContent = records.length;
    if (!records.length) {
        $('recordList').innerHTML = '<div class="empty">还没有提问记录，去「答疑」页问一句吧。</div>';
        return;
    }
    $('recordList').innerHTML = records.map((r) =>
        '<div class="record-item">' +
        '<div class="record-ico"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7"><rect x="4" y="3" width="16" height="18" rx="2"/><path d="M8 8h8M8 12h8M8 16h5"/></svg></div>' +
        '<div class="record-main"><div class="record-q">' + esc(r.q) + '</div>' +
        '<div class="record-a">' + esc(r.a) + '</div></div>' +
        '<div class="record-side"><span class="badge ' + (r.hit ? 'ok' : 'pending') + '">' + (r.hit ? '已解决' : '处理中') + '</span>' +
        '<span class="record-time">' + esc(r.time) + '</span></div></div>').join('');
}
async function loadTop() {
    try {
        const resp = await call('/api/toplist');
        log('TOPLIST → ' + resp);
        const payload = resp.startsWith('OK|') ? resp.slice(3) : '';
        if (!payload || payload === '暂无高频问题') {
            $('topList').innerHTML = '<div class="empty">暂无高频问题</div>';
            countTo($('mFeedback'), 0);
            return;
        }
        const items = payload.split(',').map((pair) => {
            const idx = pair.lastIndexOf(':');
            return { k: pair.slice(0, idx), n: Number(pair.slice(idx + 1)) || 0 };
        });
        const max = Math.max.apply(null, items.map((i) => i.n)) || 1;
        const total = items.reduce((sum, i) => sum + i.n, 0);
        countTo($('mFeedback'), total);
        const shades = ['bar-1', 'bar-2', 'bar-3'];
        $('topList').innerHTML = items.map((it, i) =>
            '<div class="chart-row">' +
            '<div class="chart-top"><span class="chart-name">' + esc(it.k) + '</span><span class="chart-num">' + it.n + ' 次</span></div>' +
            '<div class="chart-track"><div class="chart-fill ' + shades[i] + '" style="width:' + Math.max(8, Math.round(it.n / max * 100)) + '%"></div></div>' +
            '</div>').join('');
    } catch (e) { $('topList').innerHTML = '<div class="empty">加载失败</div>'; }
}
async function loadPending() {
    try {
        const resp = await call('/api/pending');
        log('PENDING → ' + resp);
        const payload = resp.startsWith('OK|') ? resp.slice(3) : '';
        if (!payload || payload === '暂无待补充问题') {
            $('pendingList').innerHTML = '<div class="empty">暂无待补充问题，知识库很完整</div>';
            countTo($('mPending'), 0);
            return;
        }
        const items = payload.split(',').map((pair) => {
            const idx = pair.lastIndexOf(':');
            return { k: pair.slice(0, idx), n: Number(pair.slice(idx + 1)) || 0 };
        });
        countTo($('mPending'), items.length);
        $('pendingList').innerHTML = items.map((it) =>
            '<div class="pending-row">' +
            '<div class="pending-info"><div class="pending-kw">' + esc(it.k) + '</div>' +
            '<div class="pending-sub">' + it.n + ' 次提问未命中</div></div>' +
            '<button class="pending-add" data-kw="' + esc(it.k) + '">补充 →</button>' +
            '</div>').join('');
        document.querySelectorAll('.pending-add').forEach((btn) => {
            btn.onclick = () => {
                $('addKeyword').value = btn.dataset.kw;
                switchView('kb');
                $('addPanel').classList.remove('hidden');
                $('addAnswer').focus();
            };
        });
    } catch (e) { $('pendingList').innerHTML = '<div class="empty">加载失败</div>'; }
}
function loadRecordData() {
    if (currentRole === 'teacher') { loadTop(); loadPending(); }
    else { renderRecords(); renderMyFeedback(); }
}

/* ---------- 退出 ---------- */
$('quitBtn').onclick = async () => {
    try { await call('/api/quit'); } catch (e) { /* ignore */ }
    term('INFO', '用户退出登录');
    currentRole = null;
    const back = new URL(location.href);
    back.searchParams.delete('role');
    back.searchParams.delete('as');
    history.replaceState(null, '', back.pathname);
    $('main').classList.add('hidden');
    $('loginCard').classList.remove('hidden');
    $('loginBtn').disabled = false;
    $('loginMsg').textContent = '';
};

/* ---------- 网址直达：?role=teacher/student 预选角色 ---------- */
(function () {
    const role = new URLSearchParams(location.search).get('role');
    if (role === 'student' || role === 'teacher') setRole(role);
})();

/* ---------- 演示直达 ?as=student/teacher ---------- */
/* 先退出旧会话并清除 Cookie，避免沿用上次登录的角色 */
(function () {
    const as = new URLSearchParams(location.search).get('as');
    if (as !== 'student' && as !== 'teacher') return;
    (async () => {
        try { await call('/api/quit'); } catch (e) { /* 旧会话可能已断开，忽略 */ }
        document.cookie.split(';').forEach((pair) => {
            const name = pair.split('=')[0].trim();
            if (name) document.cookie = name + '=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
        });
        try { await call('/api/session'); } catch (e) { /* 建立新会话 */ }
        setRole(as);
        $('username').value = as === 'teacher' ? 't2026' : 's2026';
        $('password').value = as === 'teacher' ? 'tea123' : 'stu123';
        setTimeout(() => $('loginBtn').click(), 300);
    })();
})();
