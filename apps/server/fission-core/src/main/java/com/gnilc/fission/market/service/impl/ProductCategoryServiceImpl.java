package com.gnilc.fission.market.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.market.dao.ProductCategoryDao;
import com.gnilc.fission.market.dao.ProductDao;
import com.gnilc.fission.market.entity.bo.ProductBo;
import com.gnilc.fission.market.entity.bo.ProductCategoryBo;
import com.gnilc.fission.market.entity.dto.ProductCategoryDto;
import com.gnilc.fission.market.entity.vo.ProductCategoryVo;
import com.gnilc.fission.market.service.ProductCategoryService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.StreamSupport;

@Service
public class ProductCategoryServiceImpl
        extends ServiceImpl<ProductCategoryDao, ProductCategoryBo>
        implements ProductCategoryService {
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{0,63}$");

    private final ProductDao productDao;
    private final I18nMessageService i18nMessageService;

    public ProductCategoryServiceImpl(ProductDao productDao, I18nMessageService i18nMessageService) {
        this.productDao = productDao;
        this.i18nMessageService = i18nMessageService;
    }

    @Override
    @Transactional
    public void create(ProductCategoryDto dto) {
        validate(dto, false);
        ProductCategoryBo category = new ProductCategoryBo();
        category.setName(dto.getName());
        category.setCode(dto.getCode());
        try {
            save(category);
        } catch (DataIntegrityViolationException exception) {
            throw duplicate(exception);
        }
    }

    @Override
    @Transactional
    public void update(ProductCategoryDto dto) {
        validate(dto, true);
        ProductCategoryBo category = requireForUpdate(dto.getId());
        boolean referenced = productDao.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProductBo>()
                        .eq(ProductBo::getCategoryId, category.getId())) > 0;
        Preconditions.checkCondition(!referenced || category.getCode().equals(dto.getCode()),
                i18nMessageService.get("system.market.category.code.used"));
        category.setName(dto.getName());
        category.setCode(dto.getCode());
        try {
            updateById(category);
        } catch (DataIntegrityViolationException exception) {
            throw duplicate(exception);
        }
    }

    @Override
    @Transactional
    public void remove(Long id) {
        ProductCategoryBo category = requireForUpdate(id);
        boolean referenced = productDao.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProductBo>()
                        .eq(ProductBo::getCategoryId, category.getId())) > 0;
        Preconditions.checkCondition(!referenced, i18nMessageService.get("system.market.category.remove.used"));
        Preconditions.checkError(baseMapper.hardDeleteById(category.getId()) == 1,
                i18nMessageService.get("system.market.category.remove.failed"));
    }

    @Override
    public List<ProductCategoryVo> listCategories() {
        return lambdaQuery().orderByAsc(ProductCategoryBo::getId).list().stream()
                .map(this::toVo)
                .toList();
    }

    @Override
    public ProductCategoryBo require(Long id) {
        Preconditions.checkArgument(id != null && id > 0,
                i18nMessageService.get("system.market.category.selection.required"));
        ProductCategoryBo category = getById(id);
        Preconditions.checkCondition(category != null, i18nMessageService.get("system.market.category.notFound"));
        return category;
    }

    @Override
    public ProductCategoryBo requireForUpdate(Long id) {
        Preconditions.checkArgument(id != null && id > 0,
                i18nMessageService.get("system.market.category.selection.required"));
        ProductCategoryBo category = baseMapper.selectByIdForUpdate(id);
        Preconditions.checkCondition(category != null, i18nMessageService.get("system.market.category.notFound"));
        return category;
    }

    @Override
    public Map<Long, ProductCategoryBo> findByIds(Iterable<Long> ids) {
        List<Long> idList = StreamSupport.stream(ids.spliterator(), false).distinct().toList();
        if (idList.isEmpty()) return Map.of();
        Map<Long, ProductCategoryBo> result = new LinkedHashMap<>();
        listByIds((Collection<Long>) idList).forEach(category -> result.put(category.getId(), category));
        return result;
    }

    private void validate(ProductCategoryDto dto, boolean update) {
        Preconditions.checkArgument(dto != null, i18nMessageService.get("system.market.category.input.required"));
        if (update) {
            Preconditions.checkArgument(dto.getId() != null && dto.getId() > 0,
                    i18nMessageService.get("system.market.category.selection.required"));
        }
        Preconditions.checkArgument(validName(dto.getName()),
                i18nMessageService.get("system.market.category.name.invalid"));
        Preconditions.checkArgument(dto.getCode() != null && CODE_PATTERN.matcher(dto.getCode()).matches(),
                i18nMessageService.get("system.market.category.code.invalid"));
    }

    private boolean validName(String name) {
        return name != null
                && !name.isBlank()
                && name.codePointCount(0, name.length()) <= 100
                && !Character.isWhitespace(name.codePointAt(0))
                && !Character.isWhitespace(name.codePointBefore(name.length()))
                && name.codePoints().noneMatch(Character::isISOControl);
    }

    private ProductCategoryVo toVo(ProductCategoryBo category) {
        ProductCategoryVo result = new ProductCategoryVo();
        result.setId(category.getId());
        result.setName(category.getName());
        result.setCode(category.getCode());
        result.setCreateTime(category.getCreateTime());
        result.setUpdateTime(category.getUpdateTime());
        return result;
    }

    private IllegalConditionException duplicate(DataIntegrityViolationException cause) {
        return new IllegalConditionException(i18nMessageService.get("system.market.category.duplicate"), cause);
    }
}
