(() => {
  const dialog = document.getElementById('support-report-dialog');
  const opener = document.getElementById('support-report-open');
  const form = document.getElementById('support-report-form');
  if (!dialog || !opener || !form) return;
  const content = document.getElementById('support-report-content');
  const status = document.getElementById('support-report-status');
  const success = document.getElementById('support-report-success');
  const submit = form.querySelector('[type="submit"]');
  const closers = dialog.querySelectorAll('[data-support-close]');
  let busy = false;

  opener.addEventListener('click', () => {
    form.hidden = false;
    success.hidden = true;
    status.hidden = true;
    dialog.showModal();
    content.focus();
  });
  closers.forEach(button => button.addEventListener('click', () => { if (!busy) dialog.close(); }));
  dialog.addEventListener('cancel', event => { if (busy) event.preventDefault(); });
  dialog.addEventListener('close', () => opener.focus());

  form.addEventListener('submit', async event => {
    event.preventDefault();
    if (busy || !form.reportValidity()) return;
    if (!content.value.trim()) {
      status.textContent = '내용을 입력해주세요.';
      status.hidden = false;
      content.focus();
      return;
    }
    busy = true;
    submit.disabled = true;
    opener.disabled = true;
    closers.forEach(button => { button.disabled = true; });
    status.hidden = true;
    submit.textContent = '제출 중…';
    try {
      const response = await fetch(form.action, {
        method: 'POST',
        credentials: 'same-origin',
        headers: { Accept: 'application/json', [form.dataset.csrfHeader]: form.dataset.csrfToken },
        body: new URLSearchParams(new FormData(form))
      });
      if (response.redirected || !response.headers.get('content-type')?.includes('application/json')) {
        throw new Error('로그인 상태를 확인할 수 없습니다. 새로고침 후 다시 시도해주세요.');
      }
      const result = await response.json();
      if (!response.ok) throw new Error(result.message || '제출하지 못했습니다. 잠시 후 다시 시도해주세요.');
      form.reset();
      form.hidden = true;
      success.hidden = false;
    } catch (error) {
      status.textContent = error instanceof TypeError ? '서버에 연결하지 못했습니다. 다시 시도해주세요.' : error.message;
      status.hidden = false;
    } finally {
      busy = false;
      submit.disabled = false;
      opener.disabled = false;
      closers.forEach(button => { button.disabled = false; });
      submit.textContent = '제출하기';
      if (!success.hidden) success.querySelector('button').focus();
    }
  });
})();
