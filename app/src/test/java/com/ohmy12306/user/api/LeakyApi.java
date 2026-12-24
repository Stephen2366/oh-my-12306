package com.ohmy12306.user.api;

/** 模拟将内部对象藏在泛型返回值中。 */
public interface LeakyApi {
    /** 该签名应被架构测试拒绝。 */
    java.util.List<com.ohmy12306.user.internal.PrivateService> list();
}
