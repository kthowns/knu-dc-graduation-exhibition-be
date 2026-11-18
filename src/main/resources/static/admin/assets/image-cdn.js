function resolveAdminImage(value) {
  if (/^https?:\/\//i.test(value)) return value;
  if (!/^[A-Za-z0-9_-][A-Za-z0-9._-]*$/.test(value)) return '';
  return document.body.dataset.imageCdn + '/' + value;
}
