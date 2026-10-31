package com.dc2026.exhibition.common.querydsl

import com.querydsl.core.types.dsl.Expressions
import com.querydsl.core.types.dsl.StringExpression

/** DB locale-independent byte ordering, including 가나다 order for precomposed Hangul. */
fun StringExpression.collateC(): StringExpression = Expressions.stringTemplate("collate({0} as `C`)", this)
