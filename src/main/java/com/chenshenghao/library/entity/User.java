package com.chenshenghao.library.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统账号，对应 sys_user 表。
 *
 * 管理员和读者共用一个账号表：
 * ADMIN 的 readerId 为空，READER 的 readerId 指向 reader 表。
 * 这样登录逻辑只有一套，用 role 区分能做什么。
 */
@Data
@TableName("sys_user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 登录账号：管理员是 admin，读者是自己的读者证号 */
    private String username;

    /** BCrypt 密文，绝不返回给前端 */
    @JsonIgnore
    private String password;

    /** ADMIN / READER */
    private String role;

    /** 读者角色关联的 reader.id */
    private Long readerId;

    /** 显示名 */
    private String name;

    /** 1 正常 0 禁用 */
    private Integer status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    @TableLogic
    @JsonIgnore
    private Integer deleted;
}
