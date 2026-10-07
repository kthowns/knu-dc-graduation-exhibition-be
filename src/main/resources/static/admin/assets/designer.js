document.querySelectorAll('form[data-confirm]').forEach(form => {
  form.addEventListener('submit', event => {
    if (!window.confirm(form.dataset.confirm)) event.preventDefault();
  });
});

document.querySelectorAll('.image-form').forEach(form => {
  const fileInput = form.querySelector('.image-file');
  const url = form.querySelector('input[name="url"]');
  const preview = form.querySelector('.image-preview');
  const status = form.querySelector('.upload-status');
  const button = form.querySelector('button');
  let uploading = false;
  let uploadFailed = false;

  fileInput.addEventListener('change', async () => {
    const file = fileInput.files[0];
    if (!file) return;
    button.disabled = true;
    uploadFailed = true;
    if (file.size > 5 * 1024 * 1024) {
      status.textContent = '이미지는 5MB 이하로 선택해주세요.';
      return;
    }
    uploading = true;
    fileInput.disabled = true;
    status.textContent = '이미지를 업로드하고 있습니다.';
    try {
      const data = new FormData();
      data.append('file', file);
      // Put CSRF in the header so it can be checked before multipart parsing.
      const csrf = form.querySelector('input[name="_csrf"]');
      const response = await fetch(form.dataset.uploadUrl, {
        method: 'POST', body: data, headers: { 'X-CSRF-TOKEN': csrf.value }
      });
      if (response.redirected) throw new Error('로그인이 만료되었습니다. 새로고침 후 다시 로그인해주세요.');
      if (!response.ok) {
        const error = await response.json().catch(() => ({}));
        throw new Error(error.message || '이미지 업로드에 실패했습니다. 다시 시도해주세요.');
      }
      const image = await response.json();
      url.value = image.url;
      preview.src = image.url;
      preview.hidden = false;
      uploadFailed = false;
      button.disabled = false;
      status.textContent = '업로드 완료. 저장 버튼을 눌러 적용해주세요.';
    } catch (error) {
      status.textContent = error.message;
    } finally {
      uploading = false;
      fileInput.disabled = false;
    }
  });
  form.addEventListener('submit', event => {
    if (uploading || uploadFailed || !url.value) {
      event.preventDefault();
      status.textContent = '이미지 업로드를 완료한 뒤 저장해주세요.';
    }
  });
});
