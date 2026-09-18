package com.gnilc.fission.customer.entity.vo;

import lombok.Data;

/** 客户独立会话的访问及刷新令牌。 */
@Data
public class CustomerTokenVo {
    /** 当前身份会话的 Bearer 访问令牌。 */
    private String accessToken;

    /** 当前身份会话的刷新令牌，用于续期该会话。 */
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
