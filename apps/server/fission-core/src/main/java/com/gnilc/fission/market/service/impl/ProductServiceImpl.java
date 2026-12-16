package com.gnilc.fission.market.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.image.service.ImageService;
import com.gnilc.fission.market.dao.ProductDao;
import com.gnilc.fission.market.dao.ProductOrderDao;
import com.gnilc.fission.market.entity.bo.ProductBo;
import com.gnilc.fission.market.entity.bo.ProductCategoryBo;
import com.gnilc.fission.market.entity.bo.ProductOrderBo;
import com.gnilc.fission.market.entity.dto.ProductDto;
import com.gnilc.fission.market.entity.dto.ProductPageDto;
import com.gnilc.fission.market.entity.enums.ProductStatus;
import com.gnilc.fission.market.entity.vo.AdminProductVo;
import com.gnilc.fission.market.entity.vo.ProductVo;
import com.gnilc.fission.market.service.ProductCategoryService;
import com.gnilc.fission.market.service.ProductService;
import com.gnilc.fission.utils.DecimalRules;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

@Service
public class ProductServiceImpl extends ServiceImpl<ProductDao, ProductBo>
        implements ProductService {
    private static final BigDecimal MIN_AMOUNT = new BigDecimal("0.01");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999.99");
    private static final BigDecimal MAX_RATE = new BigDecimal("100.00");

    private final ProductCategoryService productCategoryService;
    private final ProductOrderDao productOrderDao;
    private final ImageService imageService;
    private final I18nMessageService i18nMessageService;

    public ProductServiceImpl(
            ProductCategoryService productCategoryService,
            ProductOrderDao productOrderDao,
            ImageService imageService,
            I18nMessageService i18nMessageService) {
        this.productCategoryService = productCategoryService;
        this.productOrderDao = productOrderDao;
        this.imageService = imageService;
        this.i18nMessageService = i18nMessageService;
    }

    @Override
    @Transactional
    public void create(ProductDto dto) {
        validate(dto, false);
        validateReadyImage(dto.getImage());
        productCategoryService.requireForUpdate(dto.getCategoryId());
        ProductBo product = new ProductBo();
        apply(product, dto);
        product.setCategoryId(dto.getCategoryId());
        try {
            save(product);
        } catch (DuplicateKeyException exception) {
            throw duplicate(exception);
        }
    }

    @Override
    @Transactional
    public void update(ProductDto dto) {
        validate(dto, true);
        ProductBo product = requireForUpdate(dto.getId());
        if (!product.getImage().equals(dto.getImage())) {
            validateReadyImage(dto.getImage());
        }
        Preconditions.checkCondition(product.getCategoryId().equals(dto.getCategoryId()),
                i18nMessageService.get("system.market.product.category.immutable"));
        boolean used = productOrderDao.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProductOrderBo>()
                        .eq(ProductOrderBo::getProductId, product.getId())) > 0;
        boolean economicsChanged = !product.getPeriodDays().equals(dto.getPeriodDays())
                || product.getAmount().compareTo(dto.getAmount()) != 0
                || product.getDailyEarningRate().compareTo(dto.getDailyEarningRate()) != 0;
        Preconditions.checkCondition(!used || !economicsChanged,
                i18nMessageService.get("system.market.product.economics.used"));
        apply(product, dto);
        try {
            updateById(product);
        } catch (DuplicateKeyException exception) {
            throw duplicate(exception);
        }
    }

    @Override
    @Transactional
    public void remove(Long id) {
        ProductBo product = requireForUpdate(id);
        boolean used = productOrderDao.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ProductOrderBo>()
                        .eq(ProductOrderBo::getProductId, product.getId())) > 0;
        Preconditions.checkCondition(!used, i18nMessageService.get("system.market.product.remove.used"));
        Preconditions.checkError(baseMapper.hardDeleteById(product.getId()) == 1,
                i18nMessageService.get("system.market.product.remove.failed"));
    }

    @Override
    public PageResult<AdminProductVo> page(ProductPageDto dto) {
        ProductPageDto query = dto == null ? new ProductPageDto() : dto;
        IPage<ProductBo> page = lambdaQuery()
                .eq(query.getCategoryId() != null, ProductBo::getCategoryId, query.getCategoryId())
                .like(StringUtils.isNotBlank(query.getName()), ProductBo::getName, query.getName())
                .eq(query.getStatus() != null, ProductBo::getStatus, query.getStatus())
                .orderByDesc(ProductBo::getPriority)
                .orderByAsc(ProductBo::getId)
                .page(query.getPage());
        Map<Long, ProductCategoryBo> categories = productCategoryService.findByIds(
                page.getRecords().stream().map(ProductBo::getCategoryId).toList());
        return PageResult.of(page, page.getRecords().stream()
                .map(product -> {
                    AdminProductVo result = new AdminProductVo();
                    fillProduct(result, product, categories.get(product.getCategoryId()));
                    result.setDailyEarningRate(product.getDailyEarningRate());
                    return result;
                })
                .toList());
    }

    @Override
    public List<ProductVo> listProducts() {
        List<ProductBo> products = lambdaQuery()
                .orderByDesc(ProductBo::getPriority)
                .orderByAsc(ProductBo::getId)
                .list();
        Map<Long, ProductCategoryBo> categories = productCategoryService.findByIds(
                products.stream().map(ProductBo::getCategoryId).toList());
        return products.stream()
                .map(product -> toVo(product, categories.get(product.getCategoryId())))
                .toList();
    }

    @Override
    public ProductBo require(Long id) {
        Preconditions.checkArgument(id != null && id > 0,
                i18nMessageService.get("system.market.product.selection.required"));
        ProductBo product = getById(id);
        Preconditions.checkCondition(product != null, i18nMessageService.get("system.market.product.notFound"));
        return product;
    }

    @Override
    public ProductBo requireForUpdate(Long id) {
        Preconditions.checkArgument(id != null && id > 0,
                i18nMessageService.get("system.market.product.selection.required"));
        ProductBo product = baseMapper.selectByIdForUpdate(id);
        Preconditions.checkCondition(product != null, i18nMessageService.get("system.market.product.notFound"));
        return product;
    }

    @Override
    public Map<Long, ProductVo> findVoByIds(Iterable<Long> ids) {
        List<Long> idList = StreamSupport.stream(ids.spliterator(), false).distinct().toList();
        if (idList.isEmpty()) return Map.of();
        List<ProductBo> products = listByIds((Collection<Long>) idList);
        Map<Long, ProductCategoryBo> categories = productCategoryService.findByIds(
                products.stream().map(ProductBo::getCategoryId).toList());
        Map<Long, ProductVo> result = new LinkedHashMap<>();
        products.forEach(product -> result.put(
                product.getId(), toVo(product, categories.get(product.getCategoryId()))));
        return result;
    }

    @Override
    public ProductVo toVo(ProductBo product) {
        return toVo(product, productCategoryService.require(product.getCategoryId()));
    }

    private ProductVo toVo(ProductBo product, ProductCategoryBo category) {
        ProductVo result = new ProductVo();
        fillProduct(result, product, category);
        return result;
    }

    private void fillProduct(ProductVo result, ProductBo product, ProductCategoryBo category) {
        Preconditions.checkCondition(category != null, i18nMessageService.get("system.market.category.notFound"));
        result.setId(product.getId());
        result.setCategoryId(category.getId());
        result.setCategoryName(category.getName());
        result.setCategoryCode(category.getCode());
        result.setName(product.getName());
        result.setImage(product.getImage());
        result.setPeriodDays(product.getPeriodDays());
        result.setAmount(product.getAmount());
        result.setPriority(product.getPriority());
        result.setMaxActiveOrders(product.getMaxActiveOrders());
        result.setStatus(product.getStatus());
        result.setCreateTime(product.getCreateTime());
        result.setUpdateTime(product.getUpdateTime());
    }

    private void validate(ProductDto dto, boolean update) {
        Preconditions.checkArgument(dto != null, i18nMessageService.get("system.market.product.input.required"));
        if (update) {
            Preconditions.checkArgument(dto.getId() != null && dto.getId() > 0,
                    i18nMessageService.get("system.market.product.selection.required"));
        }
        Preconditions.checkArgument(dto.getCategoryId() != null && dto.getCategoryId() > 0,
                i18nMessageService.get("system.market.category.selection.required"));
        Preconditions.checkArgument(validName(dto.getName()),
                i18nMessageService.get("system.market.product.name.invalid"));
        Preconditions.checkArgument(dto.getPeriodDays() != null
                        && dto.getPeriodDays() >= 1 && dto.getPeriodDays() <= 3650,
                i18nMessageService.get("system.market.product.period.invalid"));
        Preconditions.checkArgument(validDecimal(dto.getAmount(), MIN_AMOUNT, MAX_AMOUNT),
                i18nMessageService.get("system.market.product.amount.invalid"));
        Preconditions.checkArgument(validDecimal(dto.getDailyEarningRate(), MIN_AMOUNT, MAX_RATE),
                i18nMessageService.get("system.market.product.rate.invalid"));
        Preconditions.checkArgument(dto.getPriority() != null && dto.getPriority() >= 0,
                i18nMessageService.get("system.market.product.priority.invalid"));
        Preconditions.checkArgument(dto.getMaxActiveOrders() != null && dto.getMaxActiveOrders() > 0,
                i18nMessageService.get("system.market.product.maxActiveOrders.invalid"));
        Preconditions.checkArgument(dto.getStatus() != null,
                i18nMessageService.get("system.market.product.status.required"));
        dto.setAmount(dto.getAmount().setScale(2, RoundingMode.UNNECESSARY));
        dto.setDailyEarningRate(dto.getDailyEarningRate().setScale(2, RoundingMode.UNNECESSARY));
    }

    private void validateReadyImage(String image) {
        Preconditions.checkArgument(imageService.isReady(image),
                i18nMessageService.get("system.market.product.image.invalid"));
    }

    private boolean validName(String name) {
        return name != null
                && !name.isBlank()
                && name.codePointCount(0, name.length()) <= 100
                && !Character.isWhitespace(name.codePointAt(0))
                && !Character.isWhitespace(name.codePointBefore(name.length()))
                && name.codePoints().noneMatch(Character::isISOControl);
    }

    private boolean validDecimal(BigDecimal value, BigDecimal minimum, BigDecimal maximum) {
        return value != null
                && DecimalRules.hasAtMostTwoDecimalPlaces(value)
                && value.compareTo(minimum) >= 0
                && value.compareTo(maximum) <= 0;
    }

    private void apply(ProductBo product, ProductDto dto) {
        product.setPriority(dto.getPriority());
        product.setMaxActiveOrders(dto.getMaxActiveOrders());
        product.setName(dto.getName());
        product.setImage(dto.getImage());
        product.setPeriodDays(dto.getPeriodDays());
        product.setAmount(dto.getAmount());
        product.setDailyEarningRate(dto.getDailyEarningRate());
        product.setStatus(dto.getStatus());
    }

    private IllegalConditionException duplicate(DuplicateKeyException cause) {
        return new IllegalConditionException(i18nMessageService.get("system.market.product.duplicate"), cause);
    }
}
