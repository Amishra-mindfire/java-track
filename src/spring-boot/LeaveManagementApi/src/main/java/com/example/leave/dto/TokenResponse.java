package com.example.leave.dto;

/**
 * The result of a successful login.
 *
 * @param accessToken send as {@code Authorization: Bearer <accessToken>} with every request
 * @param tokenType   always {@code Bearer}
 * @param expiresIn   seconds until the token stops working
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
}
