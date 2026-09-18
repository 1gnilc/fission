package com.gnilc.fission.s3;

/** 对象存储协议入口；远端操作不参与本地数据库事务，由业务拥有者协调生命周期。 */
public interface S3Service {
    /** 为指定对象键、声明类型和长度生成限时直传签名；返回浏览器实际需要设置的签名头。 */
    S3UploadSignature presignUpload(S3UploadRequest request);

    /** 查询远端对象元数据；HEAD 返回 404 时映射为未找到并返回 null，其他状态及网络故障继续抛出。 */
    S3ObjectMetadata getObjectMetadata(String objectKey);

    /** 请求删除指定对象，失败向调用方传播；数据库回滚不会恢复已经删除的远端对象。 */
    void deleteObject(String objectKey);
}
