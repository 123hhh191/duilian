package com.coupletstudio.persistence;

/** 接收 MyBatis 插入后回填的数据库主键。 */
public final class GeneratedId {
    private Long id;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
}
