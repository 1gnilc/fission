package com.gnilc.fission.image.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.image.entity.bo.ImageBo;
import com.gnilc.fission.image.entity.vo.ImagePresignVo;
import com.gnilc.fission.image.entity.vo.ImageVo;

/** Managed Image 生命周期服务。 */
public interface ImageService extends IService<ImageBo> {
    /** 创建 Managed Image 上传签名。 */
    ImagePresignVo presign(String contentType, Long contentLength);

    /** 校验上传对象并完成 Managed Image。 */
    ImageVo finalize(String objectKey);

    /** 分页查询已完成的 Managed Images。 */
    PageResult<ImageVo> getImagePage(PageParams params);

    /** 删除指定 Managed Image 及其对象。 */
    void removeImage(Long id);

    /** 根据 Object Key 生成公开地址。 */
    String getUrl(String objectKey);

    /** 判断 Object Key 是否对应 Ready Managed Image。 */
    boolean isReady(String objectKey);
}
