package com.dc2026.exhibition.support

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.web.context.WebApplicationContext
import java.util.UUID

fun persistSessionAdmin(context: WebApplicationContext, id: UUID) {
    context.getBean(JdbcTemplate::class.java).update(
        "insert into users (id,username,password,role,expired_at) values (?,?,?,'ADMIN',now() + interval '1 day') on conflict (id) do nothing",
        id, "session-$id", "unused-test-password"
    )
}
