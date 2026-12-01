package com.chenshenghao.library.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.chenshenghao.library.common.BusinessException;
import com.chenshenghao.library.common.LoginUser;
import com.chenshenghao.library.common.Result;
import com.chenshenghao.library.common.UserContext;
import com.chenshenghao.library.dto.BorrowDTO;
import com.chenshenghao.library.service.BorrowService;
import com.chenshenghao.library.vo.BorrowRecordVO;
import com.chenshenghao.library.vo.RenewResultVO;
import com.chenshenghao.library.vo.ReturnResultVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 借还书接口。
 *
 * 权限差异都收口在这里：管理员可以操作所有人，
 * 读者只能操作自己，且 readerId 一律取自 token，不信前端传的。
 */
@Tag(name = "02. 借阅管理", description = "借书、还书、续借、借阅记录与逾期查询")
@RestController
@RequestMapping("/api/borrows")
@RequiredArgsConstructor
public class BorrowController {

    private final BorrowService borrowService;

    @Operation(summary = "借书",
            description = "校验读者状态、图书库存、是否重复借阅；扣库存与写记录在同一事务中。"
                    + "读者身份借书时 readerId 一律取自 token，显式传别人的 id 直接 403")
    @PostMapping
    public Result<Long> borrow(@Valid @RequestBody BorrowDTO dto) {
        LoginUser user = UserContext.require();
        if (user.isReader()) {
            if (user.getReaderId() == null) {
                throw new BusinessException("当前账号未关联读者信息，请联系管理员");
            }
            // 显式传了别人的 readerId 是明确的越权意图，直接拒绝而不是悄悄改写：
            // 静默改写成自己的虽然结果安全，但前端传错参数时会毫无提示，排查起来很痛苦
            if (dto.getReaderId() != null && !dto.getReaderId().equals(user.getReaderId())) {
                throw new BusinessException(403, "不能替其他读者借书");
            }
            dto.setReaderId(user.getReaderId());
        } else if (dto.getReaderId() == null) {
            throw new BusinessException("请选择借阅读者");
        }
        return Result.success(borrowService.borrow(dto));
    }

    @Operation(summary = "还书",
            description = "按借阅记录 id 归还，重复归还会被拒绝；返回是否逾期及逾期天数")
    @PutMapping("/{id}/return")
    public Result<ReturnResultVO> returnBook(@Parameter(description = "借阅记录 id") @PathVariable Long id) {
        checkOwnership(id);
        return Result.success(borrowService.returnBook(id));
    }

    @Operation(summary = "续借",
            description = "借阅中且未逾期的记录可续借，应还时间在原到期日基础上顺延 30 天；每笔最多 1 次")
    @PutMapping("/{id}/renew")
    public Result<RenewResultVO> renew(@Parameter(description = "借阅记录 id") @PathVariable Long id) {
        checkOwnership(id);
        return Result.success(borrowService.renew(id));
    }

    @Operation(summary = "借阅记录分页",
            description = "读者只能看到自己的记录；管理员可按 readerId 过滤，overdueOnly=true 只看逾期未还")
    @GetMapping
    public Result<IPage<BorrowRecordVO>> page(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") long pageNum,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "10") long pageSize,
            @Parameter(description = "读者 id（仅管理员有效）") @RequestParam(required = false) Long readerId,
            @Parameter(description = "状态：0 借阅中，1 已归还") @RequestParam(required = false) Integer status,
            @Parameter(description = "只看逾期未还") @RequestParam(required = false) Boolean overdueOnly) {
        LoginUser user = UserContext.require();
        Long effectiveReaderId = user.isReader() ? user.getReaderId() : readerId;
        return Result.success(borrowService.pageRecords(pageNum, pageSize, effectiveReaderId, status, overdueOnly));
    }

    @Operation(summary = "逾期数量统计", description = "当前逾期未归还的记录数，可用于首页角标")
    @GetMapping("/overdue/count")
    public Result<Long> countOverdue() {
        return Result.success(borrowService.countOverdue());
    }

    /**
     * 读者只能动自己的记录，管理员跳过校验。
     */
    private void checkOwnership(Long recordId) {
        LoginUser user = UserContext.require();
        if (user.isReader()) {
            borrowService.assertBelongsTo(recordId, user.getReaderId());
        }
    }
}
