package com.chenshenghao.library.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.chenshenghao.library.common.BusinessException;
import com.chenshenghao.library.dto.ReaderDTO;
import com.chenshenghao.library.entity.BorrowRecord;
import com.chenshenghao.library.entity.Reader;
import com.chenshenghao.library.mapper.BorrowRecordMapper;
import com.chenshenghao.library.mapper.ReaderMapper;
import com.chenshenghao.library.service.ReaderService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class ReaderServiceImpl extends ServiceImpl<ReaderMapper, Reader> implements ReaderService {

    private final BorrowRecordMapper borrowRecordMapper;

    @Override
    public IPage<Reader> pageReaders(long pageNum, long pageSize, String keyword, Integer status) {
        Page<Reader> page = new Page<>(pageNum, pageSize);

        LambdaQueryWrapper<Reader> wrapper = new LambdaQueryWrapper<>();
        // 关键字同时匹配姓名或读者证号，外面套一层 and，避免和 status 的 or 串在一起
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(Reader::getName, keyword)
                    .or()
                    .like(Reader::getReaderNo, keyword));
        }
        wrapper.eq(status != null, Reader::getStatus, status)
                .orderByDesc(Reader::getId);

        return this.page(page, wrapper);
    }

    @Override
    public Reader getReader(Long id) {
        Reader reader = this.getById(id);
        if (reader == null) {
            throw new BusinessException(404, "读者不存在：id=" + id);
        }
        return reader;
    }

    @Override
    public Long createReader(ReaderDTO dto) {
        // 穿透逻辑删除查重：已删除的证号仍占用数据库唯一索引
        long sameNo = baseMapper.countByReaderNoIgnoreLogicDelete(dto.getReaderNo());
        if (sameNo > 0) {
            throw new BusinessException("读者证号已存在（含已删除的读者）：" + dto.getReaderNo());
        }

        Reader reader = new Reader();
        BeanUtils.copyProperties(dto, reader);
        // 不传状态默认正常
        if (reader.getStatus() == null) {
            reader.setStatus(1);
        }
        this.save(reader);
        return reader.getId();
    }

    @Override
    public void updateReader(Long id, ReaderDTO dto) {
        Reader old = this.getReader(id);

        // 证号被改动时才需要查重（未改动自然不会冲突）
        if (!dto.getReaderNo().equals(old.getReaderNo())) {
            long sameNo = baseMapper.countByReaderNoIgnoreLogicDelete(dto.getReaderNo());
            if (sameNo > 0) {
                throw new BusinessException("读者证号已被占用（含已删除的读者）：" + dto.getReaderNo());
            }
        }

        Reader reader = new Reader();
        reader.setId(id);
        BeanUtils.copyProperties(dto, reader);
        // status 没传就保持原值，避免被 null 覆盖
        if (dto.getStatus() == null) {
            reader.setStatus(old.getStatus());
        }
        this.updateById(reader);
    }

    @Override
    public void deleteReader(Long id) {
        this.getReader(id);

        // 还有书没还，不让删，否则借阅记录会指向一个不存在的读者
        Long borrowing = borrowRecordMapper.selectCount(new LambdaQueryWrapper<BorrowRecord>()
                .eq(BorrowRecord::getReaderId, id)
                .eq(BorrowRecord::getStatus, 0));
        if (borrowing > 0) {
            throw new BusinessException("该读者还有 " + borrowing + " 本图书未归还，不能删除");
        }

        this.removeById(id);
    }
}
