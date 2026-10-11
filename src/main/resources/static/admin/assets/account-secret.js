const copyButton = document.querySelector('#copy-password');
window.addEventListener('pagehide', () => {
  document.querySelector('#issued-password').value = '';
  copyButton.disabled = true;
});
copyButton?.addEventListener('click', async () => {
  const password = document.querySelector('#issued-password');
  const status = document.querySelector('#copy-status');
  copyButton.disabled = true;
  try {
    if (navigator.clipboard?.writeText) await navigator.clipboard.writeText(password.value);
    else {
      password.select();
      if (!document.execCommand('copy')) throw new Error('copy failed');
    }
    status.textContent = '복사했습니다. 비밀번호를 안전하게 전달해주세요.';
    copyButton.textContent = '복사 완료';
  } catch {
    status.textContent = '복사하지 못했습니다. 다시 시도해주세요.';
    copyButton.disabled = false;
  }
});
