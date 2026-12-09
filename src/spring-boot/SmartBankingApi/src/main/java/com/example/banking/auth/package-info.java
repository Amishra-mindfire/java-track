/**
 * Authentication module: registration, login, JWT issuing and the Spring Security setup.
 * <p>
 * Login checks the password and returns a signed JWT. Every other request carries that token
 * in the {@code Authorization: Bearer} header and is verified by Spring's OAuth2 resource server,
 * so the server keeps no session.
 */
package com.example.banking.auth;
