package com.chenshenghao.library.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增 / 修改图书的入参。
 * 校验规则写在这里，Controller 加 @Valid 就自动生效，
 * 前端传脏数据会被 GlobalExceptionHandler 拦下来。
 *
 * 注意：availableStock（可借数量）不接收前端传值，由 Service 根据已借出数量算出来，
 * 否则前端可以把库存改成任意数。
 */
@Data
public class BookDTO {

    @NotBlank(message = "ISBN 不能为空")
    @Size(max = 20, message = "ISBN 长度不能超过 20")
    private String isbn;

    @NotBlank(message = "书名不能为空")
    @Size(max = 100, message = "书名长度不能超过 100")
    private String title;

    @Size(max = 50, message = "作者长度不能超过 50")
    private String author;

    @Size(max = 100, message = "出版社长度不能超过 100")
    private String publisher;

    @Size(max = 50, message = "分类长度不能超过 50")
    private String category;

    @NotNull(message = "馆藏总量不能为空")
    @Min(value = 0, message = "馆藏总量不能小于 0")
    private Integer totalStock;
}
