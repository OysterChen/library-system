package com.chenshenghao.library.service;

import com.chenshenghao.library.common.BusinessException;
import com.chenshenghao.library.dto.ReaderDTO;
import com.chenshenghao.library.entity.Reader;
import com.chenshenghao.library.mapper.BorrowRecordMapper;
import com.chenshenghao.library.mapper.ReaderMapper;
import com.chenshenghao.library.service.impl.ReaderServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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

    @InjectMocks
    private ReaderServiceImpl readerService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(readerService, "baseMapper", readerMapper);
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

    // ---------- 查询 ----------

    @Test
    @DisplayName("查询不存在的读者抛 404")
    void getReader_notFound() {
        when(readerMapper.selectById(404L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> readerService.getReader(404L));

        assertEquals(404, ex.getCode());
    }
}
