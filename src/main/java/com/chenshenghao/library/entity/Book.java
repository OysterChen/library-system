package com.chenshenghao.library.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 图书实体，对应 book 表
 */
@Data
@TableName("book")
public class Book {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** ISBN 国际标准书号，业务唯一 */
    private String isbn;

    private String title;

    private String author;

    private String publisher;

    /** 分类，如 计算机/文学/历史 */
    private String category;

    /** 馆藏总量 */
    private Integer totalStock;

    /** 可借数量 */
    private Integer availableStock;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    /** 逻辑删除：0 正常 1 已删除 */
    @TableLogic
    private Integer deleted;
}
