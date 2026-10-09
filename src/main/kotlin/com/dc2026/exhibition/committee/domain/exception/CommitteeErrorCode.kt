package com.dc2026.exhibition.committee.domain.exception

import com.dc2026.exhibition.common.exception.ErrorCode
import org.springframework.http.HttpStatus

enum class CommitteeErrorCode(private val errorCode: String, private val description: String) : ErrorCode {
    DUPLICATE_TEAM("COMMITTEE_0001", "같은 이름의 팀이 이미 있습니다."),
    DUPLICATE_MEMBER("COMMITTEE_0002", "팀에 같은 이름의 팀원이 이미 있습니다."),
    LEADER_EXISTS("COMMITTEE_0003", "팀장은 한 명만 지정할 수 있습니다. 기존 팀장의 역할을 먼저 변경해주세요.");
    override fun code() = errorCode
    override fun httpStatus() = HttpStatus.CONFLICT
    override fun message() = description
}
