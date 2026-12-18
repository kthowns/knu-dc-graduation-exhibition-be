import http from 'k6/http';
import { group } from 'k6';
import exec from 'k6/execution';
import { BASE_URL, PAGE_SIZE, pickCycled, recordResponse, requestParams, think } from './config.js';

// 혼합 시나리오 가중 평균 HTTP 요청 수 (약 4.6건/iteration)
// - 작품 탐색(45%) × ~3.2 + 디자이너 탐색(25%) × ~7.0 + 전시 소개·교수·위원회(15%) × ~7.0 + 방명록(15%) × ~2.0
export const AVG_REQUESTS_PER_MIXED_ITER = 4.6;

function iterationSeed() {
  return exec.scenario.iterationInTest;
}

function getAndRecord(path, name, scenario) {
  const res = http.get(`${BASE_URL}${path}`, requestParams(name, scenario));
  recordResponse(res, name);
  return res;
}

function batchAndRecord(requests) {
  const responses = http.batch(
    requests.map((r) => ['GET', `${BASE_URL}${r.path}`, null, requestParams(r.name, r.scenario)])
  );
  for (let i = 0; i < requests.length; i += 1) {
    recordResponse(responses[i], requests[i].name);
  }
  return responses;
}

/*
 * - 시나리오 설명 : 작품 목록 지연(1,417 ms) 재현 여부 확인용 단독 조회
 * - 비중 : 100% (load-projects.js 전용)
 * - 호출 흐름 : 작품 목록(GET /api/v1/projects?page={p}&size=20) 단건 호출
 * - 호출 횟수 : iteration당 1건 (페이지 순환)
 */
export function runProjectsOnly(data) {
  const seed = iterationSeed();
  const totalPages = Math.max(1, data.projectTotalPages || 1);
  const page = seed % totalPages;
  getAndRecord(`/api/v1/projects?page=${page}&size=${PAGE_SIZE}`, 'GET /api/v1/projects', 'projects_only');
}

/*
 * - 시나리오 설명 : 작품 목록(페이징·해시태그 필터·키워드 검색·유형 필터)을 둘러보고 관심 작품 상세와 첨부 파일을 확인하는 흐름
 * - 비중 : 45% (혼합 시나리오 기준)
 * - 호출 흐름 : 작품 목록 조회(페이징 50% · 해시태그 필터+해시태그 목록 20% · 키워드 검색 20% · 유형 필터 10%) -> 대기(think) -> 작품 상세 + 파일 목록 병렬 호출
 * - 호출 횟수 : iteration당 3~4건 (평균 약 3.2건)
 */
export function runProjectJourney(data) {
  const seed = iterationSeed();
  const scenario = 'project_journey';

  group(scenario, () => {
    const totalPages = Math.max(1, data.projectTotalPages || 1);
    const page = seed % totalPages;
    const mode = seed % 10;

    if (mode < 2 && data.hashtagIds && data.hashtagIds.length > 0) {
      const hashtagId = pickCycled(data.hashtagIds, seed);
      batchAndRecord([
        {
          path: `/api/v1/projects?hashtagId=${encodeURIComponent(hashtagId)}&page=0&size=${PAGE_SIZE}`,
          name: 'GET /api/v1/projects?hashtagId',
          scenario,
        },
        { path: `/api/v1/hashtags?page=0&size=${PAGE_SIZE}`, name: 'GET /api/v1/hashtags', scenario },
      ]);
    } else if (mode < 4 && data.projectKeywords && data.projectKeywords.length > 0) {
      const keyword = pickCycled(data.projectKeywords, seed);
      getAndRecord(
        `/api/v1/projects?keyword=${encodeURIComponent(keyword)}&page=0&size=${PAGE_SIZE}`,
        'GET /api/v1/projects?keyword',
        scenario
      );
    } else if (mode === 4 && data.projectTypes && data.projectTypes.length > 0) {
      const type = pickCycled(data.projectTypes, seed);
      getAndRecord(
        `/api/v1/projects?type=${encodeURIComponent(type)}&page=0&size=${PAGE_SIZE}`,
        'GET /api/v1/projects?type',
        scenario
      );
    } else {
      getAndRecord(`/api/v1/projects?page=${page}&size=${PAGE_SIZE}`, 'GET /api/v1/projects', scenario);
    }

    const projectId = pickCycled(data.projectIds, seed);
    if (!projectId) return;

    think();

    batchAndRecord([
      { path: `/api/v1/projects/${projectId}`, name: 'GET /api/v1/projects/{projectId}', scenario },
      { path: `/api/v1/projects/${projectId}/files`, name: 'GET /api/v1/projects/{projectId}/files', scenario },
    ]);
  });
}

/*
 * - 시나리오 설명 : 디자이너 목록(페이징·키워드 검색·전공 필터)에서 디자이너 상세·연락처·아이콘·작품 목록을 보고 해당 작품 상세로 이어지는 흐름
 * - 비중 : 25% (혼합 시나리오 기준)
 * - 호출 흐름 : 디자이너 목록(페이징 60% · 키워드 검색 20% · 전공 필터 20%) -> 대기 -> 상세·연락처·아이콘·디자이너 작품 목록 4건 병렬 -> 대기 -> 작품 상세 + 파일 목록 2건 병렬
 * - 호출 횟수 : iteration당 5~7건 (해당 디자이너 작품 존재 시 7건)
 */
export function runDesignerJourney(data) {
  const seed = iterationSeed();
  const scenario = 'designer_journey';

  group(scenario, () => {
    const totalPages = Math.max(1, data.designerTotalPages || 1);
    const page = seed % totalPages;
    const mode = seed % 10;

    if (mode < 2 && data.designerKeywords && data.designerKeywords.length > 0) {
      const keyword = pickCycled(data.designerKeywords, seed);
      getAndRecord(
        `/api/v1/designers?keyword=${encodeURIComponent(keyword)}&page=0&size=${PAGE_SIZE}`,
        'GET /api/v1/designers?keyword',
        scenario
      );
    } else if (mode < 4 && data.designerMajorTypes && data.designerMajorTypes.length > 0) {
      const majorType = pickCycled(data.designerMajorTypes, seed);
      getAndRecord(
        `/api/v1/designers?majorType=${encodeURIComponent(majorType)}&page=0&size=${PAGE_SIZE}`,
        'GET /api/v1/designers?majorType',
        scenario
      );
    } else {
      getAndRecord(`/api/v1/designers?page=${page}&size=${PAGE_SIZE}`, 'GET /api/v1/designers', scenario);
    }

    const designerId = pickCycled(data.designerIds, seed);
    if (!designerId) return;

    think();

    batchAndRecord([
      { path: `/api/v1/designers/${designerId}`, name: 'GET /api/v1/designers/{designerId}', scenario },
      { path: `/api/v1/designers/${designerId}/contacts`, name: 'GET /api/v1/designers/{designerId}/contacts', scenario },
      { path: `/api/v1/designers/${designerId}/icons`, name: 'GET /api/v1/designers/{designerId}/icons', scenario },
      {
        path: `/api/v1/projects?designerId=${designerId}&page=0&size=${PAGE_SIZE}`,
        name: 'GET /api/v1/projects?designerId',
        scenario,
      },
    ]);

    const designerProjects = data.designerProjectMap ? data.designerProjectMap[designerId] : null;
    const projectId = pickCycled(designerProjects, seed);
    if (!projectId) return;

    think();

    batchAndRecord([
      { path: `/api/v1/projects/${projectId}`, name: 'GET /api/v1/projects/{projectId}', scenario },
      { path: `/api/v1/projects/${projectId}/files`, name: 'GET /api/v1/projects/{projectId}/files', scenario },
    ]);
  });
}

/*
 * - 시나리오 설명 : 전시 전경·제작 과정 이미지를 보고 교수진(전체/캠퍼스 필터)·운영위원회 탭을 둘러보는 흐름
 * - 비중 : 15% (혼합 시나리오 기준)
 * - 호출 흐름 : 전시 전경 + 제작 과정 2건 병렬 -> 대기 -> 교수 목록(전체 50% · 캠퍼스 필터 50%) -> 교수 상세 + 연락처 2건 병렬 -> 대기 -> 위원회 팀 목록 -> 팀원 목록
 * - 호출 횟수 : iteration당 최대 7건 (데이터 존재 시 7건)
 */
export function runInfoJourney(data) {
  const seed = iterationSeed();
  const scenario = 'info_journey';

  group(scenario, () => {
    batchAndRecord([
      {
        path: `/api/v1/common-images/exhibition-view?page=0&size=${PAGE_SIZE}`,
        name: 'GET /api/v1/common-images/exhibition-view',
        scenario,
      },
      {
        path: `/api/v1/common-images/making-process?page=0&size=${PAGE_SIZE}`,
        name: 'GET /api/v1/common-images/making-process',
        scenario,
      },
    ]);

    think();

    const profTotalPages = Math.max(1, data.professorTotalPages || 1);
    const profPage = seed % profTotalPages;
    if (seed % 2 === 0 && data.professorCampuses && data.professorCampuses.length > 0) {
      const campus = pickCycled(data.professorCampuses, seed);
      getAndRecord(
        `/api/v1/professors?campus=${encodeURIComponent(campus)}&page=0&size=${PAGE_SIZE}`,
        'GET /api/v1/professors?campus',
        scenario
      );
    } else {
      getAndRecord(`/api/v1/professors?page=${profPage}&size=${PAGE_SIZE}`, 'GET /api/v1/professors', scenario);
    }

    const professorId = pickCycled(data.professorIds, seed);
    if (professorId) {
      batchAndRecord([
        { path: `/api/v1/professors/${professorId}`, name: 'GET /api/v1/professors/{professorId}', scenario },
        {
          path: `/api/v1/professors/${professorId}/contacts`,
          name: 'GET /api/v1/professors/{professorId}/contacts',
          scenario,
        },
      ]);
    }

    think();

    getAndRecord('/api/v1/committee-teams', 'GET /api/v1/committee-teams', scenario);
    const teamId = pickCycled(data.teamIds, seed);
    if (teamId) {
      getAndRecord(`/api/v1/committee-teams/${teamId}/members`, 'GET /api/v1/committee-teams/{teamId}/members', scenario);
    }
  });
}

/*
 * - 시나리오 설명 : 방명록 첫 페이지를 조회하고 다음 페이지로 넘기는 흐름
 * - 비중 : 15% (혼합 시나리오 기준)
 * - 호출 흐름 : 방명록 1페이지(page=0) -> (2페이지 이상 존재 시) 대기 -> 2페이지(page=1)
 * - 호출 횟수 : iteration당 1~2건
 */
export function runGuestbookJourney(data) {
  const scenario = 'guestbook_journey';

  group(scenario, () => {
    getAndRecord(`/api/v1/guestbooks?page=0&size=${PAGE_SIZE}`, 'GET /api/v1/guestbooks', scenario);
    if ((data.guestbookTotalPages || 1) >= 2) {
      think();
      getAndRecord(`/api/v1/guestbooks?page=1&size=${PAGE_SIZE}`, 'GET /api/v1/guestbooks', scenario);
    }
  });
}

/*
 * - 시나리오 설명 : 4개 사용자 여정을 정해진 비중으로 분배 실행
 * - 분배 방식 : (iterationInTest * 37) % 100 (100과 서로소 37을 곱해 짧은 smoke.js에서도 4개 여정이 골고루 실행되고, 장기적으로 45/25/15/15% 비율 유지)
 */
export function runMixedJourney(data) {
  const bucket = (iterationSeed() * 37) % 100;
  if (bucket < 45) {
    runProjectJourney(data);
  } else if (bucket < 70) {
    runDesignerJourney(data);
  } else if (bucket < 85) {
    runInfoJourney(data);
  } else {
    runGuestbookJourney(data);
  }
}
