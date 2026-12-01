package com.chenshenghao.library.service;

import com.chenshenghao.library.common.BusinessException;
import com.chenshenghao.library.dto.ReaderDTO;
import com.chenshenghao.library.entity.Reader;
import com.chenshenghao.library.entity.User;
import com.chenshenghao.library.mapper.BorrowRecordMapper;
import com.chenshenghao.library.mapper.ReaderMapper;
import com.chenshenghao.library.mapper.UserMapper;
import com.chenshenghao.library.service.impl.ReaderServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * 读者业务单元测试。
 *
 * 重点覆盖两类容易出错的场景：
 * 1. 证号查重要穿透逻辑删除（否则会和数据库唯一索引打架，抛 500）
 * 2. 有未还图书的读者不允许删除（否则借阅记录会指向不存在的读者）
 */
@ExtendWith(MockitoExtension.class)
class ReaderServiceImplTest {

    @Mock
    private ReaderMapper readerMapper;

    @Mock
    private BorrowRecordMapper borrowRecordMapper;

    @Mock
    private UserMapper userMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private ReaderServiceImpl readerService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(readerService, "baseMapper", readerMapper);
        lenient().when(passwordEncoder.encode(anyString())).thenReturn("$2a$10$encoded");
    }

    private ReaderDTO dto(String readerNo, String name) {
        ReaderDTO d = new ReaderDTO();
        d.setReaderNo(readerNo);
        d.setName(name);
        d.setPhone("13800138000");
        return d;
    }

    private Reader existing(Long id, String readerNo, Integer status) {
        Reader r = new Reader();
        r.setId(id);
        r.setReaderNo(readerNo);
        r.setName("老名字");
        r.setStatus(status);
        return r;
    }

    // ---------- 新增 ----------

    @Test
    @DisplayName("新增读者成功，返回主键")
    void createReader_success() {
        when(readerMapper.countByReaderNoIgnoreLogicDelete("R2024009")).thenReturn(0L);
        when(readerMapper.insert(any(Reader.class))).thenAnswer(inv -> {
            ((Reader) inv.getArgument(0)).setId(99L);
            return 1;
        });

        Long id = readerService.createReader(dto("R2024009", "新读者"));

        assertEquals(99L, id);
        ArgumentCaptor<Reader> captor = ArgumentCaptor.forClass(Reader.class);
        verify(readerMapper).insert(captor.capture());
        assertEquals("R2024009", captor.getValue().getReaderNo());
        assertEquals("新读者", captor.getValue().getName());
    }

    @Test
    @DisplayName("新增读者未传状态时默认正常（1）")
    void createReader_defaultStatusIsOne() {
        when(readerMapper.countByReaderNoIgnoreLogicDelete(anyString())).thenReturn(0L);
        when(readerMapper.insert(any(Reader.class))).thenReturn(1);

        readerService.createReader(dto("R2024009", "新读者"));

        ArgumentCaptor<Reader> captor = ArgumentCaptor.forClass(Reader.class);
        verify(readerMapper).insert(captor.capture());
        assertEquals(1, captor.getValue().getStatus());
    }

    @Test
    @DisplayName("证号重复（含已逻辑删除的记录）时拒绝新增，且不落库")
    void createReader_duplicateNoRejected() {
        when(readerMapper.countByReaderNoIgnoreLogicDelete("R2024999")).thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> readerService.createReader(dto("R2024999", "重复")));

        assertTrue(ex.getMessage().contains("已存在"));
        verify(readerMapper, never()).insert(any(Reader.class));
    }

    // ---------- 修改 ----------

    @Test
    @DisplayName("修改读者成功（证号未变则不查重）")
    void updateReader_success() {
        when(readerMapper.selectById(5L)).thenReturn(existing(5L, "R2024005", 1));
        when(readerMapper.updateById(any(Reader.class))).thenReturn(1);

        assertDoesNotThrow(() -> readerService.updateReader(5L, dto("R2024005", "改后名字")));

        verify(readerMapper, never()).countByReaderNoIgnoreLogicDelete(anyString());
        verify(readerMapper).updateById(any(Reader.class));
    }

    @Test
    @DisplayName("修改不存在的读者抛 404")
    void updateReader_notFound() {
        when(readerMapper.selectById(404L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> readerService.updateReader(404L, dto("R2024005", "x")));

        assertEquals(404, ex.getCode());
        verify(readerMapper, never()).updateById(any(Reader.class));
    }

    @Test
    @DisplayName("换成一个已被占用的证号时拒绝修改")
    void updateReader_duplicateNoRejected() {
        when(readerMapper.selectById(5L)).thenReturn(existing(5L, "R2024005", 1));
        when(readerMapper.countByReaderNoIgnoreLogicDelete("R2024006")).thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> readerService.updateReader(5L, dto("R2024006", "x")));

        assertTrue(ex.getMessage().contains("已被占用"));
        verify(readerMapper, never()).updateById(any(Reader.class));
    }

    @Test
    @DisplayName("修改时未传状态，保持原状态不被 null 覆盖")
    void updateReader_keepStatusWhenNull() {
        when(readerMapper.selectById(5L)).thenReturn(existing(5L, "R2024005", 1));
        when(readerMapper.updateById(any(Reader.class))).thenReturn(1);

        readerService.updateReader(5L, dto("R2024005", "新名字"));

        ArgumentCaptor<Reader> captor = ArgumentCaptor.forClass(Reader.class);
        verify(readerMapper).updateById(captor.capture());
        assertEquals(1, captor.getValue().getStatus());
        assertEquals(5L, captor.getValue().getId());
    }

    // ---------- 删除 ----------

    @Test
    @DisplayName("无未还图书时删除成功")
    void deleteReader_success() {
        when(readerMapper.selectById(5L)).thenReturn(existing(5L, "R2024005", 1));
        when(borrowRecordMapper.selectCount(any())).thenReturn(0L);
        when(readerMapper.deleteById(5L)).thenReturn(1);

        readerService.deleteReader(5L);

        verify(readerMapper).deleteById(5L);
    }

    @Test
    @DisplayName("有未还图书时拒绝删除")
    void deleteReader_hasUnreturnedBooks() {
        when(readerMapper.selectById(5L)).thenReturn(existing(5L, "R2024005", 1));
        when(borrowRecordMapper.selectCount(any())).thenReturn(2L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> readerService.deleteReader(5L));

        assertTrue(ex.getMessage().contains("2"));
        verify(readerMapper, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("删除不存在的读者抛 404")
    void deleteReader_notFound() {
        when(readerMapper.selectById(404L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> readerService.deleteReader(404L));

        assertEquals(404, ex.getCode());
        verify(borrowRecordMapper, never()).selectCount(any());
        verify(readerMapper, never()).deleteById(anyLong());
    }

    // ---------- 读者与登录账号的联动 ----------

    @Test
    @DisplayName("新增读者时同步创建登录账号，账号=读者证号、初始密码加密存储")
    void createReader_alsoCreatesLoginAccount() {
        when(readerMapper.countByReaderNoIgnoreLogicDelete("R2024009")).thenReturn(0L);
        when(readerMapper.insert(any(Reader.class))).thenAnswer(inv -> {
            ((Reader) inv.getArgument(0)).setId(99L);
            return 1;
        });
        when(userMapper.selectByUsernameIgnoreLogicDelete("R2024009")).thenReturn(null);

        readerService.createReader(dto("R2024009", "新读者"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).insert(captor.capture());
        User account = captor.getValue();
        assertEquals("R2024009", account.getUsername(), "登录账号应等于读者证号");
        assertEquals(99L, account.getReaderId(), "账号要关联到新建读者的 id");
        assertEquals("新读者", account.getName());
        assertEquals("READER", account.getRole());
        assertEquals("$2a$10$encoded", account.getPassword(), "密码必须是加密后的，不能存明文");
        assertEquals(1, account.getStatus());
        verify(passwordEncoder).encode("123456");
    }

    @Test
    @DisplayName("证号有历史删除账号时复活它，不再插入新账号（否则撞唯一索引）")
    void createReader_reviveDeletedAccount() {
        when(readerMapper.countByReaderNoIgnoreLogicDelete("R2024009")).thenReturn(0L);
        when(readerMapper.insert(any(Reader.class))).thenAnswer(inv -> {
            ((Reader) inv.getArgument(0)).setId(99L);
            return 1;
        });
        User deleted = new User();
        deleted.setId(7L);
        deleted.setUsername("R2024009");
        deleted.setPassword(null);
        when(userMapper.selectByUsernameIgnoreLogicDelete("R2024009")).thenReturn(deleted);

        readerService.createReader(dto("R2024009", "新读者"));

        verify(userMapper, never()).insert(any(User.class));
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).overwriteAccount(captor.capture());
        assertEquals(7L, captor.getValue().getId());
        assertEquals(99L, captor.getValue().getReaderId(), "复活后要指向新的读者 id");
        assertEquals("$2a$10$encoded", captor.getValue().getPassword(), "历史账号没有密码时要补默认密码");
    }

    @Test
    @DisplayName("改读者证号时同步改登录账号，且不重置密码")
    void updateReader_syncAccountUsername() {
        when(readerMapper.selectById(5L)).thenReturn(existing(5L, "R2024005", 1));
        when(readerMapper.countByReaderNoIgnoreLogicDelete("R2024100")).thenReturn(0L);
        when(readerMapper.updateById(any(Reader.class))).thenReturn(1);
        User account = new User();
        account.setId(8L);
        account.setUsername("R2024005");
        account.setPassword("$2a$10$oldhash");
        when(userMapper.selectByReaderIdIgnoreLogicDelete(5L)).thenReturn(account);

        readerService.updateReader(5L, dto("R2024100", "改后名字"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).overwriteAccount(captor.capture());
        assertEquals("R2024100", captor.getValue().getUsername(), "登录账号要跟着证号改");
        assertEquals("改后名字", captor.getValue().getName());
        assertEquals("$2a$10$oldhash", captor.getValue().getPassword(), "改资料不能把密码重置掉");
    }

    @Test
    @DisplayName("禁用读者时账号一并禁用，否则禁用的人还能登录")
    void updateReader_disableSyncsAccount() {
        when(readerMapper.selectById(5L)).thenReturn(existing(5L, "R2024005", 1));
        when(readerMapper.updateById(any(Reader.class))).thenReturn(1);
        User account = new User();
        account.setId(8L);
        account.setPassword("$2a$10$oldhash");
        when(userMapper.selectByReaderIdIgnoreLogicDelete(5L)).thenReturn(account);

        ReaderDTO d = dto("R2024005", "老名字");
        d.setStatus(0);
        readerService.updateReader(5L, d);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).overwriteAccount(captor.capture());
        assertEquals(0, captor.getValue().getStatus());
    }

    @Test
    @DisplayName("删除读者时连带删除登录账号")
    void deleteReader_alsoRemovesAccount() {
        when(readerMapper.selectById(5L)).thenReturn(existing(5L, "R2024005", 1));
        when(borrowRecordMapper.selectCount(any())).thenReturn(0L);
        when(readerMapper.deleteById(5L)).thenReturn(1);

        readerService.deleteReader(5L);

        verify(userMapper).removeByReaderId(5L);
    }

    // ---------- 查询 ----------

    @Test
    @DisplayName("查询不存在的读者抛 404")
    void getReader_notFound() {
        when(readerMapper.selectById(404L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> readerService.getReader(404L));

        assertEquals(404, ex.getCode());
    }

    // ---------- 管理员重置密码 ----------

    @Test
    @DisplayName("重置密码：把账号密码打回初始值，并顺带恢复启用状态")
    void resetPassword_overwritesHash() {
        when(readerMapper.selectById(5L)).thenReturn(existing(5L, "R2024005", 1));
        User account = new User();
        account.setId(8L);
        account.setUsername("R2024005");
        account.setPassword("$2a$10$oldhash");
        account.setStatus(0);
        when(userMapper.selectByReaderIdIgnoreLogicDelete(5L)).thenReturn(account);

        String pwd = readerService.resetPassword(5L);

        assertEquals("123456", pwd, "演示环境直接回显初始密码，方便管理员转告");
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).overwriteAccount(captor.capture());
        assertEquals("$2a$10$encoded", captor.getValue().getPassword(), "重置必须覆盖成初始密码的密文");
        assertEquals(1, captor.getValue().getStatus(), "重置密码同时解锁账号");
    }

    @Test
    @DisplayName("重置密码：读者从来没有账号时顺手补建一个")
    void resetPassword_createsMissingAccount() {
        when(readerMapper.selectById(5L)).thenReturn(existing(5L, "R2024005", 1));
        when(userMapper.selectByReaderIdIgnoreLogicDelete(5L)).thenReturn(null);
        when(userMapper.selectByUsernameIgnoreLogicDelete("R2024005")).thenReturn(null);

        readerService.resetPassword(5L);

        verify(userMapper).insert(any(User.class));
    }

    @Test
    @DisplayName("重置密码：读者不存在时抛 404")
    void resetPassword_readerNotFound() {
        when(readerMapper.selectById(404L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> readerService.resetPassword(404L));

        assertEquals(404, ex.getCode());
        verify(userMapper, never()).overwriteAccount(any());
    }
}
