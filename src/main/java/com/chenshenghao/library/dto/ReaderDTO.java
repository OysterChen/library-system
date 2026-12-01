package com.chenshenghao.library.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增 / 修改读者的入参
 */
@Data
public class ReaderDTO {

    @NotBlank(message = "读者证号不能为空")
    @Size(max = 20, message = "读者证号长度不能超过 20")
    private String readerNo;

    @NotBlank(message = "姓名不能为空")
    @Size(max = 50, message = "姓名长度不能超过 50")
    private String name;

    /** 可空；填了就必须是合法手机号（@Pattern 对 null 视为通过） */
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱长度不能超过 100")
    private String email;

    /** 1 正常 0 禁用；不传默认按正常处理 */
    private Integer status;
}
