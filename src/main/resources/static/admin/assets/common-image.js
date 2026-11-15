document.querySelectorAll('form[data-confirm]').forEach(form => {
  form.addEventListener('submit', event => {
    if (!window.confirm(form.dataset.confirm)) event.preventDefault();
  });
});

const form = document.querySelector('#common-image-form');
if (form) {
  const input = form.querySelector('#image-file');
  const url = form.querySelector('input[name="url"]');
  const preview = form.querySelector('#image-preview');
  const status = form.querySelector('#upload-status');
  const save = form.querySelector('button[type="submit"]');
  let ready = Boolean(url.value);
  function showPreview() {
    const allowed = /^(?:\/api\/images\/|https?:\/\/)/.test(url.value);
    preview.hidden = !url.value || !allowed;
    if (url.value && allowed) preview.src = url.value; else preview.removeAttribute('src');
  }
  showPreview();
  save.disabled = !ready;
  input.addEventListener('change', async () => {
    const file = input.files[0];
    if (!file) return;
    ready = false;
    save.disabled = true;
    if (file.size > 8 * 1024 * 1024) { status.textContent = '이미지는 8MB 이하로 선택해주세요.'; return; }
    input.disabled = true;
    status.textContent = '이미지를 업로드하고 있습니다.';
    try {
      const data = new FormData();
      data.append('file', file);
      const response = await fetch(form.dataset.uploadUrl, {
        method: 'POST', body: data,
        headers: { 'X-CSRF-TOKEN': form.querySelector('input[name="_csrf"]').value }
      });
      if (response.redirected) throw new Error('로그인이 만료되었습니다. 새로고침 후 다시 로그인해주세요.');
      if (!response.ok) {
        const error = await response.json().catch(() => ({}));
        throw new Error(error.message || '이미지 업로드에 실패했습니다. 다시 선택해주세요.');
      }
      const result = await response.json();
      if (!result.url) throw new Error('이미지 URL을 받지 못했습니다. 다시 선택해주세요.');
      url.value = result.url;
      showPreview();
      ready = true;
      status.textContent = '업로드 완료. 저장을 눌러 적용해주세요.';
    } catch (error) { status.textContent = error.message; }
    finally { input.disabled = false; save.disabled = !ready; }
  });
  form.addEventListener('submit', event => {
    if (!ready || !url.value) { event.preventDefault(); status.textContent = '이미지 업로드를 완료해주세요.'; }
  });
}
