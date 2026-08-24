package com.gnilc.fission.customer.entity.vo;

import lombok.Data;

/**
 * Customer 登录令牌。
 */
@Data
public class CustomerTokenVo {
    /** Customer Session 的 Access Token。 */
    private String accessToken;

    /** Customer Session 的 Refresh Token。 */
    private String refreshToken;

    /**
     * 创建 Customer Token Pair 响应。
     *
     * @param accessToken Access Token
     * @param refreshToken Refresh Token
     * @return Customer Token Pair
     */
    public static CustomerTokenVo of(String accessToken, String refreshToken) {
        CustomerTokenVo token = new CustomerTokenVo();
        token.setAccessToken(accessToken);
        token.setRefreshToken(refreshToken);
        return token;
    }
}
