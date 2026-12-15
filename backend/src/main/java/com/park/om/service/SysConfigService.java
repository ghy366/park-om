package com.park.om.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.park.om.common.exception.BusinessException;
import com.park.om.entity.SysConfig;
import com.park.om.mapper.SysConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 系统配置服务
 */
@Service
@RequiredArgsConstructor
public class SysConfigService {

    private final SysConfigMapper configMapper;

    /**
     * 全部配置项（按类型/键名排序）
     */
    public List<SysConfig> listAll() {
        return configMapper.selectList(new LambdaQueryWrapper<SysConfig>()
                .orderByAsc(SysConfig::getConfigType)
                .orderByAsc(SysConfig::getConfigKey));
    }

    /**
     * 修改配置值
     */
    @Transactional
    public void updateValue(Long id, String value) {
        SysConfig config = configMapper.selectById(id);
        if (config == null) {
            throw new BusinessException("配置项不存在");
        }
        config.setConfigValue(value);
        configMapper.updateById(config);
    }
}
