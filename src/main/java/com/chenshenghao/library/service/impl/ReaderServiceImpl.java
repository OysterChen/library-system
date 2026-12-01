package com.chenshenghao.library.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.chenshenghao.library.common.BusinessException;
import com.chenshenghao.library.common.Role;
import com.chenshenghao.library.dto.ReaderDTO;
import com.chenshenghao.library.entity.BorrowRecord;
import com.chenshenghao.library.entity.Reader;
import com.chenshenghao.library.entity.User;
import com.chenshenghao.library.mapper.BorrowRecordMapper;
import com.chenshenghao.library.mapper.ReaderMapper;
import com.chenshenghao.library.mapper.UserMapper;
import com.chenshenghao.library.service.ReaderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReaderServiceImpl extends ServiceImpl<ReaderMapper, Reader> implements ReaderService {

    /** 新读者账号的初始密码。演示用简单密码，真实系统应改成随机初始密码 + 首次登录强制修改 */
    public static final String DEFAULT_PASSWORD = "123456";

    private final BorrowRecordMapper borrowRecordMapper;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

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
    @Transactional(rollbackFor = Exception.class)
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

        // 建账号和建读者必须一起成功：只建了读者而没建账号，这个人就登不进系统
        createAccountFor(reader);
        return reader.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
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

        // 证号即登录账号，姓名是显示名，状态决定能否登录——三者都要同步
        syncAccountFor(reader);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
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
        // 读者没了，账号也必须失效，否则删掉的人还能继续登录
        userMapper.removeByReaderId(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String resetPassword(Long readerId) {
        Reader reader = this.getReader(readerId);

        User account = userMapper.selectByReaderIdIgnoreLogicDelete(readerId);
        if (account == null) {
            // 历史数据里可能有没开过账号的读者，重置时顺手补一个
            createAccountFor(reader);
            return DEFAULT_PASSWORD;
        }

        account.setReaderId(reader.getId());
        account.setName(reader.getName());
        account.setUsername(reader.getReaderNo());
        account.setRole(Role.READER);
        account.setStatus(1);
        // 重置就是要把密码打回初始值，这里和改资料不同，必须覆盖密码
        account.setPassword(passwordEncoder.encode(DEFAULT_PASSWORD));
        userMapper.overwriteAccount(account);

        log.info("管理员重置了读者 {} 的登录密码", reader.getReaderNo());
        return DEFAULT_PASSWORD;
    }

    /**
     * 给新读者建登录账号：账号 = 读者证号，初始密码 = {@link #DEFAULT_PASSWORD}。
     *
     * 若同名账号曾存在且已被逻辑删除（删过同证号的读者），直接复活它，
     * 因为 uk_username 唯一索引挡着，插新的会直接报 DuplicateKeyException。
     */
    private void createAccountFor(Reader reader) {
        User existing = userMapper.selectByUsernameIgnoreLogicDelete(reader.getReaderNo());
        if (existing != null) {
            writeAccount(existing, reader);
            log.info("读者 {} 的账号已存在（历史删除记录），已复活", reader.getReaderNo());
            return;
        }

        User account = new User();
        account.setUsername(reader.getReaderNo());
        account.setPassword(passwordEncoder.encode(DEFAULT_PASSWORD));
        account.setRole(Role.READER);
        account.setReaderId(reader.getId());
        account.setName(reader.getName());
        account.setStatus(reader.getStatus() == null ? 1 : reader.getStatus());

        try {
            userMapper.insert(account);
        } catch (DuplicateKeyException e) {
            // 并发下两个人同时加同一个证号，或库里有手工插入的同名账号
            throw new BusinessException("登录账号 " + reader.getReaderNo() + " 已被占用，请换一个读者证号");
        }
    }

    /**
     * 读者资料变更后同步账号：证号改了要改登录名，姓名改了要改显示名，禁用要能挡住登录。
     * 定位账号优先按 reader_id，其次按新证号，都没有就补建一个。
     */
    private void syncAccountFor(Reader reader) {
        User existing = userMapper.selectByReaderIdIgnoreLogicDelete(reader.getId());
        if (existing == null) {
            createAccountFor(reader);
            return;
        }
        writeAccount(existing, reader);
    }

    /** 把读者资料覆盖到账号上。已逻辑删除的账号会被一并复活。 */
    private void writeAccount(User account, Reader reader) {
        account.setUsername(reader.getReaderNo());
        account.setReaderId(reader.getId());
        account.setName(reader.getName());
        account.setRole(Role.READER);
        account.setStatus(reader.getStatus() == null ? 1 : reader.getStatus());
        // 已存在的账号不动密码，避免管理员改个手机号就把人家密码重置了
        if (account.getPassword() == null || account.getPassword().isBlank()) {
            account.setPassword(passwordEncoder.encode(DEFAULT_PASSWORD));
        }

        try {
            userMapper.overwriteAccount(account);
        } catch (DuplicateKeyException e) {
            throw new BusinessException("登录账号 " + reader.getReaderNo() + " 已被其他账号占用，请换一个读者证号");
        }
    }
}
