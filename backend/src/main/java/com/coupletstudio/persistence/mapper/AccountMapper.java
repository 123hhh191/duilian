package com.coupletstudio.persistence.mapper;

import com.coupletstudio.persistence.entity.Account;
import java.util.Optional;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AccountMapper {
    String COLUMNS = "id, login_name, password_hash, role, status, created_at, updated_at";

    @Select("""
            SELECT `id`, `login_name`, `password_hash`, `role`, `status`, `created_at`, `updated_at`
            FROM `account`
            WHERE `id` = #{id}
            """)
    Optional<Account> findById(@Param("id") Long id);

    @Select("SELECT " + COLUMNS + " FROM account WHERE login_name = #{loginName}")
    Optional<Account> findByLogin(@Param("loginName") String loginName);

    @Insert("""
            INSERT INTO account (login_name, password_hash, role, status)
            VALUES (#{loginName}, #{passwordHash}, #{role}, 'ACTIVE')
            """)
    void insert(@Param("loginName") String loginName, @Param("passwordHash") String passwordHash,
                @Param("role") String role);
}
