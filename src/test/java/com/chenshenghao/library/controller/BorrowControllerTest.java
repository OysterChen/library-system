package com.chenshenghao.library.controller;

import com.chenshenghao.library.common.BusinessException;
import com.chenshenghao.library.common.LoginUser;
import com.chenshenghao.library.common.Role;
import com.chenshenghao.library.common.UserContext;
import com.chenshenghao.library.dto.BorrowDTO;
import com.chenshenghao.library.service.BorrowService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 借书接口的越权防护测试。
 *
 * 这一类逻辑没法在 Service 层测——它依赖「当前登录人是谁」，
 * 而登录人是拦截器塞进 ThreadLocal 的，所以只能在 Controller 层测。
 */
@ExtendWith(MockitoExtension.class)
class BorrowControllerTest {

    @Mock
    private BorrowService borrowService;

    @InjectMocks
    private BorrowController borrowController;

    @AfterEach
    void tearDown() {
        // ThreadLocal 不清会污染下一个测试用例（同线程复用）
        UserContext.clear();
    }

    private void loginAsReader(Long readerId) {
        UserContext.set(new LoginUser(10L, "R2024001", "小猫咪", Role.READER, readerId));
    }

    private void loginAsAdmin() {
        UserContext.set(new LoginUser(1L, "admin", "系统管理员", Role.ADMIN, null));
    }

    private BorrowDTO dto(Long bookId, Long readerId) {
        BorrowDTO d = new BorrowDTO();
        d.setBookId(bookId);
        d.setReaderId(readerId);
        return d;
    }

    @Test
    @DisplayName("读者显式传别人的 readerId 借书，直接 403，不能静默改写成自己")
    void readerCannotBorrowForOthers() {
        loginAsReader(1L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowController.borrow(dto(1L, 2L)));

        assertEquals(403, ex.getCode());
        assertTrue(ex.getMessage().contains("不能替其他读者"));
        // 关键：根本没有走进业务层，一行数据都不会落
        verify(borrowService, never()).borrow(any());
    }

    @Test
    @DisplayName("读者不传 readerId 借书，后端自动补成自己的 id")
    void readerBorrowWithoutReaderId() {
        loginAsReader(1L);
        when(borrowService.borrow(any())).thenReturn(100L);

        borrowController.borrow(dto(1L, null));

        verify(borrowService).borrow(argThat(d ->
                d.getBookId().equals(1L) && d.getReaderId().equals(1L)));
    }

    @Test
    @DisplayName("读者传自己的 readerId 借书正常放行")
    void readerBorrowWithOwnReaderId() {
        loginAsReader(1L);
        when(borrowService.borrow(any())).thenReturn(100L);

        borrowController.borrow(dto(1L, 1L));

        verify(borrowService).borrow(argThat(d -> d.getReaderId().equals(1L)));
    }

    @Test
    @DisplayName("管理员借书必须指定读者，不指定则报错")
    void adminMustSpecifyReader() {
        loginAsAdmin();

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowController.borrow(dto(1L, null)));

        assertTrue(ex.getMessage().contains("请选择借阅读者"));
        verify(borrowService, never()).borrow(any());
    }

    @Test
    @DisplayName("管理员可以替任意读者借书")
    void adminCanBorrowForAnyone() {
        loginAsAdmin();
        when(borrowService.borrow(any())).thenReturn(100L);

        borrowController.borrow(dto(1L, 3L));

        verify(borrowService).borrow(argThat(d -> d.getReaderId().equals(3L)));
    }

    @Test
    @DisplayName("账号未关联读者时借书给出明确提示，不是 NullPointerException")
    void readerWithoutReaderIdRejected() {
        loginAsReader(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowController.borrow(dto(1L, null)));

        assertTrue(ex.getMessage().contains("未关联读者"));
        verify(borrowService, never()).borrow(any());
    }
}
