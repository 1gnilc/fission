package com.gnilc.fission.image.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.image.dao.ImageDao;
import com.gnilc.fission.image.entity.bo.ImageBo;
import com.gnilc.fission.image.entity.enums.ImageStatus;
import com.gnilc.fission.image.entity.vo.ImagePresignVo;
import com.gnilc.fission.image.entity.vo.ImageVo;
import com.gnilc.fission.image.service.ImageService;
import com.gnilc.fission.s3.S3ObjectMetadata;
import com.gnilc.fission.s3.S3Properties;
import com.gnilc.fission.s3.S3Service;
import com.gnilc.fission.s3.S3UploadRequest;
import com.gnilc.fission.s3.S3UploadSignature;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 基于 S3 Object 的 Managed Image 生命周期实现。 */
@Service
public class ImageServiceImpl extends ServiceImpl<ImageDao, ImageBo> implements ImageService {
    private static final Logger log = LoggerFactory.getLogger(ImageServiceImpl.class);
    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp");

    private final S3Service s3Service;
    private final S3Properties properties;
    private final I18nMessageService i18nMessageService;
    private final Clock clock;

    /** 创建 Managed Image 服务。 */
    public ImageServiceImpl(
            S3Service s3Service,
            S3Properties properties,
            I18nMessageService i18nMessageService,
            Clock clock) {
        this.s3Service = s3Service;
        this.properties = properties;
        this.i18nMessageService = i18nMessageService;
        this.clock = clock;
    }

    /** 创建 Managed Image 上传签名。 */
    @Override
    @Transactional
    public ImagePresignVo presign(String contentType, Long contentLength) {
        Preconditions.checkArgument(EXTENSIONS.containsKey(contentType),
                i18nMessageService.get("system.image.contentType.unsupported"));
        Preconditions.checkArgument(contentLength != null && contentLength > 0,
                i18nMessageService.get("system.image.contentLength.invalid"));
        Preconditions.checkArgument(contentLength <= properties.getMaxFileSize(),
                i18nMessageService.get("system.image.contentLength.tooLarge"));

        Instant now = clock.instant();
        String objectKey = createObjectKey(contentType, now);
        S3UploadSignature signature = s3Service.presignUpload(new S3UploadRequest(
                objectKey,
                contentType,
                contentLength,
                properties.getPresignExpiry()));

        ImageBo image = new ImageBo();
        image.setObjectKey(objectKey);
        image.setContentType(contentType);
        image.setContentLength(contentLength);
        image.setStatus(ImageStatus.PENDING);
        // 待确认记录的保留期限独立于直传签名有效期；签名到期不等同于记录已经清理。
        image.setExpiresAt(now.plus(properties.getPendingRetention()));
        save(image);

        ImagePresignVo result = new ImagePresignVo();
        result.setObjectKey(objectKey);
        result.setUploadUrl(signature.getUploadUrl().toString());
        result.setMethod("PUT");
        result.setHeaders(signature.getHeaders());
        result.setExpiresAt(signature.getExpiresAt());
        return result;
    }

    /** 校验上传对象并完成 Managed Image。 */
    @Override
    @Transactional
    public ImageVo finalize(String objectKey) {
        Preconditions.checkArgument(StringUtils.isNotEmpty(objectKey),
                i18nMessageService.get("system.image.objectKey.required"));
        ImageBo image = getByObjectKey(objectKey);
        Preconditions.checkCondition(image != null, i18nMessageService.get("system.image.notFound"));
        if (image.getStatus() == ImageStatus.READY) {
            return toVo(image);
        }
        Preconditions.checkCondition(image.getExpiresAt() == null || clock.instant().isBefore(image.getExpiresAt()),
                i18nMessageService.get("system.image.upload.expired"));

        S3ObjectMetadata metadata = s3Service.getObjectMetadata(objectKey);
        boolean matches = metadata != null
                && image.getContentType().equalsIgnoreCase(StringUtils.trimToEmpty(metadata.getContentType()))
                && image.getContentLength() == metadata.getContentLength()
                && metadata.getContentLength() <= properties.getMaxFileSize();
        if (!matches) {
            // 不匹配的上传对象不能成为可用图片；S3 删除是外部副作用，不受后续数据库事务回滚恢复。
            s3Service.deleteObject(objectKey);
            throw new IllegalConditionException(i18nMessageService.get("system.image.metadata.mismatch"));
        }

        image.setStatus(ImageStatus.READY);
        image.setExpiresAt(null);
        updateById(image);
        return toVo(image);
    }

    /** 分页查询已完成的 Managed Images。 */
    @Override
    public PageResult<ImageVo> getImagePage(PageParams params) {
        IPage<ImageBo> page = lambdaQuery()
                .eq(ImageBo::getStatus, ImageStatus.READY)
                .orderByDesc(ImageBo::getId)
                .page(params.getPage());
        return PageResult.of(page, page.getRecords().stream().map(this::toVo).toList());
    }

    /** 删除图片对象并逻辑删除管理记录，不级联改写已保存的业务对象键引用。 */
    @Override
    @Transactional
    public void removeImage(Long id) {
        Preconditions.checkArgument(id != null, i18nMessageService.get("system.image.selection.required"));
        ImageBo image = getById(id);
        Preconditions.checkCondition(image != null, i18nMessageService.get("system.image.notFound"));
        s3Service.deleteObject(image.getObjectKey());
        removeById(id);
    }

    /** 根据 Object Key 生成公开地址。 */
    @Override
    public String getUrl(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            throw new IllegalArgumentException("S3 object key must not be blank.");
        }
        return StringUtils.stripEnd(properties.getPublicBaseUrl().trim(), "/")
                + "/"
                + StringUtils.stripStart(objectKey.trim(), "/");
    }

    /** 判断 Object Key 是否对应 Ready Managed Image。 */
    @Override
    public boolean isReady(String objectKey) {
        return StringUtils.isNotEmpty(objectKey)
                && lambdaQuery()
                .eq(ImageBo::getObjectKey, objectKey)
                .eq(ImageBo::getStatus, ImageStatus.READY)
                .exists();
    }

    /** 按 Object Key 查询 Managed Image。 */
    ImageBo getByObjectKey(String objectKey) {
        return lambdaQuery().eq(ImageBo::getObjectKey, objectKey).one();
    }

    /** 清理已过期的 Pending Managed Images。 */
    @Scheduled(
            cron = "${app.s3.cleanup-cron:0 0 3 * * *}",
            zone = "${app.s3.cleanup-zone:UTC}")
    public void cleanupExpiredPendingImages() {
        Instant now = clock.instant();
        List<ImageBo> expired = lambdaQuery()
                .eq(ImageBo::getStatus, ImageStatus.PENDING)
                .le(ImageBo::getExpiresAt, now)
                .list();
        for (ImageBo image : expired) {
            try {
                s3Service.deleteObject(image.getObjectKey());
                baseMapper.hardDeleteById(image.getId());
            } catch (RuntimeException exception) {
                // 逐项清理失败仅记录当前对象，保留其记录供下次任务继续处理，其他过期对象仍可清理。
                log.warn("Failed to clean expired image objectKey={}", image.getObjectKey(), exception);
            }
        }
    }

    /** 创建按 UTC 日期分区的唯一 Object Key。 */
    private String createObjectKey(String contentType, Instant now) {
        LocalDate date = now.atZone(ZoneOffset.UTC).toLocalDate();
        return "images/" + date.format(DateTimeFormatter.ofPattern("yyyy/MM/dd"))
                + "/" + UUID.randomUUID() + "." + EXTENSIONS.get(contentType);
    }

    /** 将 Managed Image 持久化记录转换为输出。 */
    private ImageVo toVo(ImageBo image) {
        ImageVo result = new ImageVo();
        result.setId(image.getId());
        result.setObjectKey(image.getObjectKey());
        result.setUrl(getUrl(image.getObjectKey()));
        result.setContentType(image.getContentType());
        result.setContentLength(image.getContentLength());
        result.setStatus(image.getStatus());
        result.setCreateTime(image.getCreateTime());
        return result;
    }
}
