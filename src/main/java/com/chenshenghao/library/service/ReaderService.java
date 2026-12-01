package com.chenshenghao.library.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.chenshenghao.library.dto.ReaderDTO;
import com.chenshenghao.library.entity.Reader;

/**
 * 读者业务接口
 */
public interface ReaderService extends IService<Reader> {

    /**
     * 分页查询：关键字同时匹配姓名和读者证号
     */
    IPage<Reader> pageReaders(long pageNum, long pageSize, String keyword, Integer status);

    Reader getReader(Long id);

    Long createReader(ReaderDTO dto);

    void updateReader(Long id, ReaderDTO dto);

    /**
     * 删除读者：存在未归还记录时拒绝
     */
    void deleteReader(Long id);
}
