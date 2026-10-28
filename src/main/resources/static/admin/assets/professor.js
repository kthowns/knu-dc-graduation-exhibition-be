document.querySelectorAll('form[data-confirm]').forEach(form => {
  form.addEventListener('submit', event => {
    if (!window.confirm(form.dataset.confirm)) event.preventDefault();
  });
});

const profile = document.querySelector('#professor-profile');
if (profile) {
  const form = profile.closest('form');
  const input = profile.querySelector('#profile-file');
  const url = profile.querySelector('input[name="profileImageUrl"]');
  const preview = profile.querySelector('#profile-preview');
  const status = profile.querySelector('#profile-status');
  const save = form.querySelector('button[type="submit"], button.button-primary');
  let state = 'ready';
  function showPreview() {
    const allowed = /^(?:\/api\/images\/|https?:\/\/)/.test(url.value);
    preview.hidden = !url.value || !allowed;
    if (url.value && allowed) preview.src = url.value; else preview.removeAttribute('src');
  }
  showPreview();
  input.addEventListener('change', async () => {
    const file = input.files[0];
    if (!file) return;
    state = 'error';
    save.disabled = true;
    if (file.size > 8 * 1024 * 1024) { status.textContent = '이미지는 8MB 이하로 선택해주세요.'; return; }
    state = 'uploading';
    input.disabled = true;
    profile.querySelector('#profile-remove').disabled = true;
    status.textContent = '이미지를 업로드하고 있습니다.';
    try {
      const data = new FormData();
      data.append('file', file);
      const response = await fetch(profile.dataset.uploadUrl, {
        method: 'POST', body: data,
        headers: { 'X-CSRF-TOKEN': form.querySelector('input[name="_csrf"]').value }
      });
      if (response.redirected) throw new Error('로그인이 만료되었습니다. 새로고침 후 다시 로그인해주세요.');
      if (!response.ok) {
        const error = await response.json().catch(() => ({}));
        throw new Error(error.message || '이미지 업로드에 실패했습니다. 다시 선택해주세요.');
      }
      url.value = (await response.json()).url;
      showPreview();
      state = 'ready';
      status.textContent = '업로드 완료. 기본 정보 저장을 눌러 적용해주세요.';
    } catch (error) { state = 'error'; status.textContent = error.message; }
    finally {
      input.disabled = false;
      profile.querySelector('#profile-remove').disabled = false;
      save.disabled = state !== 'ready';
    }
  });
  profile.querySelector('#profile-remove').addEventListener('click', () => {
    url.value = '';
    input.value = '';
    state = 'ready';
    save.disabled = false;
    showPreview();
    status.textContent = '저장하면 프로필 이미지 연결이 제거됩니다.';
  });
  form.addEventListener('submit', event => {
    if (state !== 'ready') { event.preventDefault(); status.textContent = '이미지 업로드를 완료하거나 이미지를 제거해주세요.'; }
  });
}
