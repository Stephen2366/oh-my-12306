package com.ohmy12306.ticket.internal;

/** 故意跨域持有实现并绕过 Mapper。 */
public record IllegalClient(com.ohmy12306.user.internal.PrivateService service, java.sql.Connection connection) {}
