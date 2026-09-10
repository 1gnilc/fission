package com.gnilc.fission.customer.entity.dto;

import jakarta.validation.constraints.Email;
import lombok.Data;

/** Customer 可修改的完整 Profile。 */
@Data
public class CustomerProfileDto {
    /** Customer 展示昵称。 */
    private String nickname;

    /** Customer 头像的 Managed Image Object Key。 */
    private String avatarObjectKey;

    /** Customer 可选邮箱。 */
    @Email
    private String email;
}
