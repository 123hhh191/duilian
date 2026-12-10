package com.coupletstudio.persistence.entity;

/** Spring Session JDBC 管理的二进制会话属性，以会话主键和属性名定位。 */
public record SpringSessionAttribute(
        String sessionPrimaryId,
        String attributeName,
        byte[] attributeBytes
) {
}
