const $ = (id) => document.getElementById(id);
let currentRole = null;

/** 统一调用后端接口：GET 返回 JSON，POST 返回服务端原文应答。 */
async function call(path, body) {
    const options = body === undefined
        ? { method: 'GET' }
        : { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) };
    const response = await fetch(path, options);
    return response.text();
}

function log(text) {
    const time = new Date().toLocaleTimeString('zh-CN', { hour12: false });
    const line = document.createElement('div');
    line.textContent = '[' + time + '] ' + text;
    $('log').prepend(line);
}

function esc(text) {
    const div = document.createElement('div');
    div.textContent = text;
    return div.innerHTML;
}

async function init() {
    try {
        const response = await fetch('/api/session');
        const data = await response.json();
        $('banner').textContent = data.banner || '(空)';
        log('SESSION → ' + (data.banner || '(空)'));
    } catch (e) {
        $('banner').textContent = 'ERR|无法连接网页网关：' + e.message;
    }
}

$('loginBtn').onclick = async () => {
    const role = $('role').value;
    const username = $('username').value.trim();
    const password = $('password').value;
    $('loginMsg').textContent = '';
    if (!username || !password) {
        $('loginMsg').textContent = 'ERR|用户名和密码不能为空';
        return;
    }
    try {
        const resp = await call('/api/login', { role, username, password });
        log('LOGIN → ' + resp);
        if (resp.startsWith('OK|')) {
            $('loginMsg').textContent = '';
            currentRole = role;
            $('loginCard').classList.add('hidden');
            $('main').classList.remove('hidden');
            $('who').textContent = (role === 'teacher' ? '教师' : '学生') + ' · ' + username;
            $('navUser').textContent = (role === 'teacher' ? '教师' : '学生') + ' · ' + username;
            $('studentPanel').classList.toggle('hidden', role !== 'student');
            $('teacherPanel').classList.toggle('hidden', role !== 'teacher');
        } else {
            $('loginMsg').textContent = resp.replace(/^ERR\|/, '')
                + (resp.indexOf('网络异常') >= 0 ? '（请按 F5 刷新页面后重试）' : '');
            if (resp.startsWith('ERR|登录失败次数')) {
                $('loginBtn').disabled = true;
            }
        }
    } catch (e) {
        $('loginMsg').textContent = '网络异常：' + e.message + '（请按 F5 刷新页面后重试）';
    }
};

$('askBtn').onclick = async () => {
    const keyword = $('askKeyword').value.trim();
    if (!keyword) {
        log('ERR|关键词不能为空');
        return;
    }
    try {
        const resp = await call('/api/ask', { keyword });
        log('ASK → ' + resp);
        const parts = resp.split('|');
        if (parts[0] === 'OK') {
            $('aPoint').textContent = parts[1] || '';
            $('aAnswer').textContent = parts[2] || '';
            $('aAdvice').textContent = parts[3] || '';
            $('answerCard').classList.remove('hidden');
        } else {
            $('answerCard').classList.add('hidden');
        }
    } catch (e) {
        log('ERR|网络异常：' + e.message);
    }
};

$('feedbackBtn').onclick = async () => {
    const keyword = $('feedbackKeyword').value.trim();
    if (!keyword) {
        log('ERR|关键词不能为空');
        return;
    }
    try {
        const resp = await call('/api/feedback', { keyword });
        log('FEEDBACK → ' + resp);
    } catch (e) {
        log('ERR|网络异常：' + e.message);
    }
};

$('topBtn').onclick = async () => {
    try {
        const resp = await call('/api/toplist');
        log('TOPLIST → ' + resp);
        const payload = resp.startsWith('OK|') ? resp.slice(3) : '';
        if (!payload) {
            $('topList').innerHTML = '<div class="muted">' + esc(resp) + '</div>';
            return;
        }
        if (payload === '暂无高频问题') {
            $('topList').innerHTML = '<div class="muted">暂无高频问题</div>';
            return;
        }
        const items = payload.split(',').map((pair) => {
            const index = pair.lastIndexOf(':');
            return { keyword: pair.slice(0, index), count: Number(pair.slice(index + 1)) || 0 };
        });
        const max = Math.max(...items.map((item) => item.count), 1);
        $('topList').innerHTML = items.map((item) =>
            '<div class="bar-row"><span>' + esc(item.keyword) + '</span>' +
            '<div class="bar-track"><div class="bar" style="width:' + (item.count / max * 100) + '%"></div></div>' +
            '<b>' + item.count + '</b></div>'
        ).join('');
    } catch (e) {
        log('ERR|网络异常：' + e.message);
    }
};

$('addBtn').onclick = async () => {
    const keyword = $('addKeyword').value.trim();
    const answer = $('addAnswer').value.trim();
    const advice = $('addAdvice').value.trim();
    if (!keyword || !answer) {
        log('ERR|关键词和解答不能为空');
        return;
    }
    try {
        const resp = await call('/api/add', { keyword, answer, advice });
        log('ADD → ' + resp);
        if (resp.startsWith('OK|')) {
            $('addKeyword').value = '';
            $('addAnswer').value = '';
            $('addAdvice').value = '';
        }
    } catch (e) {
        log('ERR|网络异常：' + e.message);
    }
};

$('quitBtn').onclick = async () => {
    try {
        const resp = await call('/api/quit');
        log('QUIT → ' + resp);
    } catch (e) {
        log('ERR|网络异常：' + e.message);
    }
    currentRole = null;
    $('navUser').textContent = '未登录';
    $('main').classList.add('hidden');
    $('loginCard').classList.remove('hidden');
    $('answerCard').classList.add('hidden');
    $('loginBtn').disabled = false;
};

document.querySelectorAll('.chip').forEach((chip) => {
    chip.onclick = () => {
        $('askKeyword').value = chip.textContent;
        $('askBtn').click();
    };
});

init();
