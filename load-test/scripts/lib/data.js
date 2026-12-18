import http from 'k6/http';
import { BASE_URL, PAGE_SIZE } from './config.js';

const MAX_DISCOVERY_PAGES = 5;
const MAX_KEYWORDS = 20;

function fetchJson(path) {
  const res = http.get(`${BASE_URL}${path}`, {
    tags: { name: 'setup_discovery', scenario: 'setup' },
  });
  if (res.status !== 200) {
    console.warn(`Setup request failed: ${path} -> ${res.status}`);
    return null;
  }
  try {
    return res.json();
  } catch (e) {
    console.warn(`Setup JSON parse failed: ${path} -> ${e}`);
    return null;
  }
}

function collectPaged(basePath, onItem) {
  let totalPages = 1;
  for (let page = 0; page < Math.min(totalPages, MAX_DISCOVERY_PAGES); page += 1) {
    const sep = basePath.includes('?') ? '&' : '?';
    const body = fetchJson(`${basePath}${sep}page=${page}&size=${PAGE_SIZE}`);
    const pageData = body && body.data;
    if (!pageData || !Array.isArray(pageData.content)) {
      break;
    }
    if (typeof pageData.totalPages === 'number' && pageData.totalPages > 0) {
      totalPages = pageData.totalPages;
    }
    for (const item of pageData.content) {
      onItem(item);
    }
  }
  return totalPages;
}

function addUnique(set, value, limit) {
  if (!value || set.has(value)) return;
  if (limit && set.size >= limit) return;
  set.add(value);
}

function extractKeyword(text, length) {
  if (!text || typeof text !== 'string') return null;
  const compact = text.replace(/\s+/g, '').trim();
  if (!compact) return null;
  return compact.slice(0, length);
}

export function fetchTestData() {
  const projectIds = [];
  const designerIds = [];
  const professorIds = [];
  const hashtagIds = [];
  const designerProjectMap = {};

  const projectKeywordSet = new Set();
  const projectTypeSet = new Set();
  const designerKeywordSet = new Set();
  const designerMajorTypeSet = new Set();
  const professorCampusSet = new Set();

  const projectTotalPages = collectPaged('/api/v1/projects', (item) => {
    if (!item || !item.id) return;
    projectIds.push(item.id);
    if (item.designerId) {
      if (!designerProjectMap[item.designerId]) {
        designerProjectMap[item.designerId] = [];
      }
      designerProjectMap[item.designerId].push(item.id);
    }
    addUnique(projectKeywordSet, extractKeyword(item.title, 2), MAX_KEYWORDS);
    addUnique(projectTypeSet, item.type);
  });

  const designerTotalPages = collectPaged('/api/v1/designers', (item) => {
    if (!item || !item.id) return;
    designerIds.push(item.id);
    addUnique(designerKeywordSet, extractKeyword(item.name, 2), MAX_KEYWORDS);
    addUnique(designerMajorTypeSet, item.majorType);
  });

  const professorTotalPages = collectPaged('/api/v1/professors', (item) => {
    if (!item || !item.id) return;
    professorIds.push(item.id);
    addUnique(professorCampusSet, item.campus);
  });

  const hashtagBody = fetchJson(`/api/v1/hashtags?page=0&size=${PAGE_SIZE}`);
  const hashtagContent = hashtagBody && hashtagBody.data && hashtagBody.data.content;
  if (Array.isArray(hashtagContent)) {
    for (const tag of hashtagContent) {
      if (tag && tag.id) hashtagIds.push(tag.id);
    }
  }

  const teamIds = [];
  const teamBody = fetchJson('/api/v1/committee-teams');
  if (teamBody && Array.isArray(teamBody.data)) {
    for (const team of teamBody.data) {
      if (team && team.id) teamIds.push(team.id);
    }
  }

  const guestbookBody = fetchJson(`/api/v1/guestbooks?page=0&size=${PAGE_SIZE}`);
  const guestbookTotalPages =
    (guestbookBody && guestbookBody.data && typeof guestbookBody.data.totalPages === 'number'
      ? guestbookBody.data.totalPages
      : 1) || 1;

  const projectKeywords = Array.from(projectKeywordSet);
  const projectTypes = Array.from(projectTypeSet);
  const designerKeywords = Array.from(designerKeywordSet);
  const designerMajorTypes = Array.from(designerMajorTypeSet);
  const professorCampuses = Array.from(professorCampusSet);

  const summary = {
    projects: projectIds.length,
    projectTotalPages,
    projectKeywords: projectKeywords.length,
    projectTypes: projectTypes.length,
    designers: designerIds.length,
    designerTotalPages,
    designerKeywords: designerKeywords.length,
    designerMajorTypes: designerMajorTypes.length,
    professors: professorIds.length,
    professorTotalPages,
    professorCampuses: professorCampuses.length,
    teams: teamIds.length,
    hashtags: hashtagIds.length,
    guestbookTotalPages,
  };
  console.log(`Setup discovered test data: ${JSON.stringify(summary)}`);

  return {
    projectIds,
    projectTotalPages,
    projectKeywords,
    projectTypes,
    designerProjectMap,
    designerIds,
    designerTotalPages,
    designerKeywords,
    designerMajorTypes,
    professorIds,
    professorTotalPages,
    professorCampuses,
    teamIds,
    hashtagIds,
    guestbookTotalPages,
  };
}
