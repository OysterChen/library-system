package com.chenshenghao.library.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.chenshenghao.library.common.RequireRole;
import com.chenshenghao.library.common.Result;
import com.chenshenghao.library.common.Role;
import com.chenshenghao.library.dto.ReaderDTO;
import com.chenshenghao.library.entity.Reader;
import com.chenshenghao.library.service.ReaderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 读者接口
 */
@RequireRole(Role.ADMIN)
@Tag(name = "03. 读者管理", description = "读者的分页查询、详情、新增、修改、删除")
@RestController
@RequestMapping("/api/readers")
@RequiredArgsConstructor
public class ReaderController {

    private final ReaderService readerService;

    @Operation(summary = "分页查询读者", description = "关键字同时匹配姓名和读者证号")
    @GetMapping
    public Result<IPage<Reader>> page(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") long pageNum,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "10") long pageSize,
            @Parameter(description = "关键字：姓名或读者证号") @RequestParam(required = false) String keyword,
            @Parameter(description = "状态：1 正常，0 禁用") @RequestParam(required = false) Integer status) {
        return Result.success(readerService.pageReaders(pageNum, pageSize, keyword, status));
    }

    @Operation(summary = "查询读者详情")
    @GetMapping("/{id}")
    public Result<Reader> detail(@Parameter(description = "读者 id") @PathVariable Long id) {
        return Result.success(readerService.getReader(id));
    }

    @Operation(summary = "新增读者", description = "读者证号唯一，不传 status 默认为 1 正常")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody ReaderDTO dto) {
        return Result.success(readerService.createReader(dto));
    }

    @Operation(summary = "修改读者", description = "读者证号不能与其他读者重复")
    @PutMapping("/{id}")
    public Result<Void> update(@Parameter(description = "读者 id") @PathVariable Long id,
                               @Valid @RequestBody ReaderDTO dto) {
        readerService.updateReader(id, dto);
        return Result.success();
    }

    @Operation(summary = "删除读者", description = "逻辑删除；存在未归还图书时拒绝")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@Parameter(description = "读者 id") @PathVariable Long id) {
        readerService.deleteReader(id);
        return Result.success();
    }

    @Operation(summary = "重置读者登录密码",
            description = "管理员把读者的密码重置为初始密码 123456，适用于读者忘记密码")
    @PutMapping("/{id}/password/reset")
    public Result<String> resetPassword(@Parameter(description = "读者 id") @PathVariable Long id) {
        return Result.success(readerService.resetPassword(id));
    }
}
