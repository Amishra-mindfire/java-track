/**
 * REST controllers (the C of MVC): one class per resource, with every endpoint of the API.
 * <p>
 * A controller only deals with HTTP: it validates the request format ({@code @Valid}, path
 * constraints), states the role an endpoint needs ({@code @PreAuthorize}), calls a service and turns
 * the result into a response DTO and status code. It holds no business rules.
 * <p>
 * Uses: {@code service}, {@code dto}, {@code model}, {@code security}, {@code validation}.
 */
package com.example.banking.controller;
