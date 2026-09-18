package com.gnilc.fission.customer.entity.dto;

import jakarta.validation.constraints.Email;
import lombok.Data;

/** 当前客户完整替换昵称、头像和邮箱的输入。 */
@Data
public class CustomerProfileDto {
    /** 完整更新的展示昵称，必填、至多 255 个字符且首尾不得为空白。 */
    private String nickname;

    /** 已就绪的头像托管图片对象键，至多 500 个字符；null 清除头像，空字符串无效。 */
    private String avatarObjectKey;

    /** 可选合法邮箱，至多 255 个字符；null 清除邮箱，空字符串无效。 */
    @Email
    private String email;
}
