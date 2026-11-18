document.querySelectorAll('form[data-confirm]').forEach(form => {
  form.addEventListener('submit', event => {
    if (!window.confirm(form.dataset.confirm)) event.preventDefault();
  });
});

const projectForm = document.querySelector('#project-form');
if (projectForm) {
  const list = document.querySelector('#project-files');
  const template = document.querySelector('#project-file-template');
  const save = document.querySelector('#project-save');
  const saveStatus = document.querySelector('#project-save-status');
  const designerSelect = projectForm.querySelector('#designer');
  const thumbnail = projectForm.querySelector('#thumbnail');
  const boothImageInput = projectForm.querySelector('#booth-image-file');
  const boothImageUrl = projectForm.querySelector('#boothImageUrl');
  const boothImagePreview = projectForm.querySelector('#booth-image-preview');
  const boothImageStatus = projectForm.querySelector('#booth-image-status');
  const boothImageRemove = projectForm.querySelector('#booth-image-remove');
  const hashtags = projectForm.querySelector('#hashtags');
  function validateHashtags() {
    const tags = hashtags.value.split(',').map(tag => tag.trim()).filter(Boolean)
      .map(tag => tag.startsWith('#') ? tag.slice(1) : tag);
    hashtags.setCustomValidity(tags.length > 3 || tags.some(tag => !tag.length || tag.length > 10)
      ? '해시태그는 최대 3개, 각 10자 이내로 입력해주세요.' : '');
  }
  hashtags.addEventListener('input', validateHashtags);
  validateHashtags();

  boothImageRemove.addEventListener('click', () => {
    boothImageUrl.value = '';
    boothImagePreview.hidden = true;
    boothImagePreview.removeAttribute('src');
    boothImageRemove.hidden = true;
    boothImageStatus.textContent = '부스 이미지가 제거됩니다. 작품 저장을 눌러 적용해주세요.';
  });
  boothImageInput.addEventListener('change', async () => {
    const file = boothImageInput.files[0];
    if (!file) return;
    if (file.size > 8 * 1024 * 1024) {
      boothImageStatus.textContent = '이미지는 8MB 이하로 선택해주세요.';
      boothImageInput.value = '';
      return;
    }
    boothImageInput.disabled = true;
    boothImageStatus.textContent = '부스 이미지를 업로드하고 있습니다.';
    try {
      const data = new FormData();
      data.append('file', file);
      const response = await fetch(projectForm.dataset.uploadUrl, {
        method: 'POST', body: data,
        headers: { 'X-CSRF-TOKEN': projectForm.querySelector('input[name="_csrf"]').value }
      });
      if (response.redirected) throw new Error('로그인이 만료되었습니다. 새로고침 후 다시 로그인해주세요.');
      if (!response.ok) {
        const error = await response.json().catch(() => ({}));
        throw new Error(error.message || '부스 이미지 업로드에 실패했습니다. 다시 선택해주세요.');
      }
      const image = await response.json();
      boothImageUrl.value = image.url;
      boothImagePreview.src = resolveAdminImage(image.url);
      boothImagePreview.hidden = false;
      boothImageRemove.hidden = false;
      boothImageStatus.textContent = '업로드 완료. 작품 저장을 눌러 적용해주세요.';
    } catch (error) {
      boothImageStatus.textContent = error.message;
    } finally {
      boothImageInput.disabled = false;
      boothImageInput.value = '';
    }
  });

  function fileCount(type) {
    return list.querySelectorAll(`.project-file-row[data-file-type="${type}"]`).length;
  }

  function videoId(value) {
    try {
      const url = new URL(value);
      if (!['https:', 'http:'].includes(url.protocol) || url.username || url.password || url.port) return null;
      const path = url.pathname.replace(/\/$/, '');
      let id = null;
      if (url.hostname === 'youtu.be') id = path.slice(1);
      if (['youtube.com', 'www.youtube.com', 'm.youtube.com', 'music.youtube.com'].includes(url.hostname)) {
        if (path === '/watch') id = url.searchParams.get('v');
        else id = path.match(/^\/(?:embed|shorts|live)\/([A-Za-z0-9_-]{11})$/)?.[1] || null;
      }
      if (['youtube-nocookie.com', 'www.youtube-nocookie.com'].includes(url.hostname) && path.startsWith('/embed/')) id = path.slice(7);
      return id && /^[A-Za-z0-9_-]{11}$/.test(id) ? id : null;
    } catch { return null; }
  }

  function renumber() {
    list.querySelectorAll('.project-file-row').forEach((row, index) => {
      row.querySelectorAll('[data-field]').forEach(input => {
        input.name = `files[${index}].${input.dataset.field}`;
      });
      row.querySelector('[data-field="priority"]').value = index;
      const url = row.querySelector('[data-field="url"]');
      url.id = `file-url-${index}`;
      const label = row.querySelector('.file-url-label') || row.querySelector('label[for]');
      if (label) label.htmlFor = url.id;
    });
    save.disabled = (designerSelect != null && !designerSelect.value) ||
      [...list.children].some(row => row.dataset.state === 'uploading' || row.dataset.state === 'error');
    const selected = thumbnail.value;
    thumbnail.replaceChildren(new Option('선택 안 함', ''));
    list.querySelectorAll('.project-file-row[data-file-type="IMAGE"]').forEach((row, index) => {
      const value = row.querySelector('[data-field="url"]').value.trim();
      if (value) thumbnail.add(new Option(`이미지 ${index + 1}`, value));
    });
    thumbnail.value = [...thumbnail.options].some(option => option.value === selected) ? selected : '';
    document.querySelector('[data-add-file="IMAGE"]').disabled = fileCount('IMAGE') >= 10;
    document.querySelector('[data-add-file="VIDEO"]').disabled = fileCount('VIDEO') >= 1;
  }

  function preview(row) {
    const value = row.querySelector('[data-field="url"]').value.trim();
    const image = row.querySelector('.media-image');
    const frame = row.querySelector('.media-video');
    const video = row.dataset.fileType === 'VIDEO';
    image.hidden = video || !value;
    const imageSrc = video ? '' : resolveAdminImage(value);
    if (imageSrc) image.src = imageSrc; else image.removeAttribute('src');
    const id = video ? videoId(value) : null;
    frame.hidden = !id;
    if (id) frame.src = `https://www.youtube.com/embed/${id}`; else frame.removeAttribute('src');
    if (video) row.querySelector('.file-status').textContent = id ? 'YouTube 영상 미리보기' : '올바른 YouTube 영상 링크를 입력해주세요.';
  }

  function initialize(row) {
    row.dataset.state = 'ready';
    row.querySelector('[data-field="url"]').addEventListener('change', () => preview(row));
    row.querySelector('[data-remove]').addEventListener('click', () => { row.remove(); renumber(); });
    row.querySelectorAll('[data-move]').forEach(button => button.addEventListener('click', () => {
      if (button.dataset.move === 'up' && row.previousElementSibling) list.insertBefore(row, row.previousElementSibling);
      if (button.dataset.move === 'down' && row.nextElementSibling) list.insertBefore(row.nextElementSibling, row);
      renumber();
    }));
    const fileInput = row.querySelector('.project-image-file');
    if (fileInput) fileInput.addEventListener('change', async () => {
      const file = fileInput.files[0];
      if (!file) return;
      const status = row.querySelector('.file-status');
      row.dataset.state = 'error';
      if (file.size > 8 * 1024 * 1024) { status.textContent = '이미지는 8MB 이하로 선택해주세요.'; renumber(); return; }
      row.dataset.state = 'uploading';
      fileInput.disabled = true;
      status.textContent = '이미지를 업로드하고 있습니다.';
      renumber();
      try {
        const data = new FormData();
        data.append('file', file);
        const response = await fetch(projectForm.dataset.uploadUrl, {
          method: 'POST', body: data,
          headers: { 'X-CSRF-TOKEN': projectForm.querySelector('input[name="_csrf"]').value }
        });
        if (response.redirected) throw new Error('로그인이 만료되었습니다. 새로고침 후 다시 로그인해주세요.');
        if (!response.ok) {
          const error = await response.json().catch(() => ({}));
          throw new Error(error.message || '이미지 업로드에 실패했습니다. 다시 선택해주세요.');
        }
        const image = await response.json();
        row.querySelector('[data-field="url"]').value = image.url;
        row.dataset.state = 'ready';
        status.textContent = '업로드 완료. 작품 저장을 눌러 적용해주세요.';
        preview(row);
      } catch (error) { row.dataset.state = 'error'; status.textContent = error.message; }
      finally { fileInput.disabled = false; renumber(); }
    });
  }

  list.querySelectorAll('.project-file-row').forEach(initialize);
  designerSelect?.addEventListener('change', renumber);
  document.querySelectorAll('[data-add-file]').forEach(button => button.addEventListener('click', () => {
    const row = template.content.firstElementChild.cloneNode(true);
    const type = button.dataset.addFile;
    if (fileCount(type) >= (type === 'IMAGE' ? 10 : 1)) return;
    row.dataset.fileType = type;
    row.querySelector('[data-field="fileType"]').value = type;
    row.querySelector('.file-heading').textContent = type === 'VIDEO' ? 'YouTube 영상' : '이미지';
    row.querySelector('.file-url-label').textContent = type === 'VIDEO' ? 'YouTube 링크' : '이미지 URL';
    row.querySelector('[data-field="url"]').readOnly = type !== 'VIDEO';
    if (type === 'VIDEO') row.querySelector('.image-upload').remove();
    list.appendChild(row);
    initialize(row);
    renumber();
  }));
  projectForm.addEventListener('submit', event => {
    renumber();
    const invalid = fileCount('IMAGE') > 10 || fileCount('VIDEO') > 1 || [...list.children].some(row => row.dataset.state !== 'ready' ||
      !row.querySelector('[data-field="url"]').value.trim() ||
      (row.dataset.fileType === 'VIDEO' && !videoId(row.querySelector('[data-field="url"]').value.trim())));
    if (invalid) {
      event.preventDefault();
      saveStatus.hidden = false;
      saveStatus.textContent = '파일 업로드를 완료하고 올바른 YouTube 링크를 입력해주세요.';
    }
  });
  renumber();
}
