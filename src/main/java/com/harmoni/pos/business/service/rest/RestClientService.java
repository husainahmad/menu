package com.harmoni.pos.business.service.rest;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.harmoni.pos.http.response.RestAPIResponse;
import io.netty.channel.ChannelOption;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.reactivestreams.Publisher;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;

import java.io.Serializable;
import java.time.Duration;
/**
 * Service class for making reactive HTTP REST API calls using {@link WebClient}.
 * <p>
 * Supports GET, POST, PUT, and DELETE methods with token-based authorization.
 * Automatically handles common HTTP status codes and logs errors.
 * </p>
 *
 * <p><strong>Supported Status Handlers:</strong></p>
 * <ul>
 *     <li>400 Bad Request</li>
 *     <li>401 Unauthorized</li>
 *     <li>204 No Content</li>
 *     <li>500 Internal Server Error</li>
 * </ul>
 *
 * @author husainahmad
 */
@RequiredArgsConstructor
@Service
@Slf4j
public class RestClientService implements Serializable {

    private static final String LOG_BAD_REQUEST = "BAD_REQUEST Server Response {}";
    private static final String LOG_NO_CONTENT = "LOG_NO_CONTENT Server Response {}";
    private static final String LOG_UN_AUTHORIZED = "LOG_UN_AUTHORIZED Server Response {}";
    private static final String LOG_FORBIDDEN = "FORBIDDEN Server Response {}";
    private static final String LOG_INTERNAL_SERVER_ERROR = "INTERNAL_SERVER_ERROR Server Response {}";
    private static final String BEARER = "Bearer ";
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /**
     * Shared client with a bounded connect/response window. A downstream call
     * that cannot reach the auth service must fail instead of blocking the
     * request thread indefinitely.
     */
    private static final WebClient webClient = buildWebClient();

    private static WebClient buildWebClient() {
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 5_000)
                .responseTimeout(Duration.ofSeconds(10));
        return WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
    }

    /**
     * Sends a POST request with the given request body and authentication token.
     *
     * @param token      Bearer token
     * @param url        Request URL
     * @param publisher  Request body as a {@link Publisher}
     * @param className  Class type of the body
     * @return {@link Mono} emitting {@link RestAPIResponse}
     */
    public Mono<RestAPIResponse> post(String token, String url, Publisher<?> publisher, Class<?> className) {
        return webClient.post()
                .uri(url)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .header(HttpHeaders.AUTHORIZATION, BEARER.concat(token))
                .body(publisher, className)
                .retrieve()
                .onStatus(HttpStatus.NO_CONTENT::equals, this::handleNoContent)
                .onStatus(HttpStatus.BAD_REQUEST::equals, this::handleBadRequest)
                .onStatus(HttpStatus.FORBIDDEN::equals, this::handleForbidden)
                .onStatus(HttpStatus.INTERNAL_SERVER_ERROR::equals, this::handleInternalServerError)
                .onStatus(HttpStatus.UNAUTHORIZED::equals, this::handleUnAuthorized)
                .bodyToMono(RestAPIResponse.class);
    }

    /**
     * Sends a GET request with Bearer token authorization.
     *
     * @param token Bearer token
     * @param url   Request URL
     * @return {@link Mono} emitting {@link RestAPIResponse}
     */
    public Mono<RestAPIResponse> get(String token, String url) {
        WebClient.ResponseSpec retrieve = webClient.get()
                .uri(url)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .header(HttpHeaders.AUTHORIZATION, BEARER.concat(token))
                .retrieve();

        retrieve.onStatus(HttpStatus.NO_CONTENT::equals, this::handleNoContent);
        retrieve.onStatus(HttpStatus.BAD_REQUEST::equals, this::handleBadRequest);
        retrieve.onStatus(HttpStatus.FORBIDDEN::equals, this::handleForbidden);
        retrieve.onStatus(HttpStatus.INTERNAL_SERVER_ERROR::equals, this::handleInternalServerError);
        retrieve.onStatus(HttpStatus.UNAUTHORIZED::equals, this::handleUnAuthorized);

        return retrieve.bodyToMono(RestAPIResponse.class);
    }

    /**
     * Sends a GET and unwraps the standard envelope into the caller's type.
     */
    public <T> Mono<T> getData(String token, String url, TypeReference<T> responseType) {
        return get(token, url)
                .flatMap(response -> response == null || response.getData() == null
                        ? Mono.empty()
                        : Mono.just(OBJECT_MAPPER.convertValue(response.getData(), responseType)));
    }

    /**
     * Sends a POST and unwraps the standard envelope into the caller's type.
     */
    public <T> Mono<T> postData(String token, String url, Publisher<?> publisher,
                                Class<?> bodyClass, TypeReference<T> responseType) {
        return post(token, url, publisher, bodyClass)
                .flatMap(response -> response == null || response.getData() == null
                        ? Mono.empty()
                        : Mono.just(OBJECT_MAPPER.convertValue(response.getData(), responseType)));
    }

    /**
     * Sends a PUT and returns the HTTP status from the envelope.
     */
    public Mono<Integer> putStatus(String token, String url, Publisher<?> publisher, Class<?> bodyClass) {
        return put(token, url, publisher, bodyClass)
                .map(RestAPIResponse::getHttpStatus)
                .defaultIfEmpty(0);
    }

    /**
     * Sends a DELETE and returns the HTTP status from the envelope.
     */
    public Mono<Integer> deleteStatus(String token, String url) {
        return delete(token, url)
                .map(RestAPIResponse::getHttpStatus)
                .defaultIfEmpty(0);
    }

    /**
     * Sends a PUT request with the given body and token.
     *
     * @param token      Bearer token
     * @param url        Request URL
     * @param publisher  Request body
     * @param className  Class type of the body
     * @return {@link Mono} emitting {@link RestAPIResponse}
     */
    public Mono<RestAPIResponse> put(String token, String url, Publisher<?> publisher, Class<?> className) {
        return webClient.put()
                .uri(url)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .header(HttpHeaders.AUTHORIZATION, BEARER.concat(token))
                .body(publisher, className)
                .retrieve()
                .onStatus(HttpStatus.NO_CONTENT::equals, this::handleNoContent)
                .onStatus(HttpStatus.BAD_REQUEST::equals, this::handleBadRequest)
                .onStatus(HttpStatus.FORBIDDEN::equals, this::handleForbidden)
                .onStatus(HttpStatus.INTERNAL_SERVER_ERROR::equals, this::handleInternalServerError)
                .onStatus(HttpStatus.UNAUTHORIZED::equals, this::handleUnAuthorized)
                .bodyToMono(RestAPIResponse.class);
    }

    /**
     * Sends a DELETE request with Bearer token.
     *
     * @param token Bearer token
     * @param url   Request URL
     * @return {@link Mono} emitting {@link RestAPIResponse}
     */
    public Mono<RestAPIResponse> delete(String token, String url) {
        return webClient.delete()
                .uri(url)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .header(HttpHeaders.AUTHORIZATION, BEARER.concat(token))
                .retrieve()
                .onStatus(HttpStatus.NO_CONTENT::equals, this::handleNoContent)
                .onStatus(HttpStatus.BAD_REQUEST::equals, this::handleBadRequest)
                .onStatus(HttpStatus.FORBIDDEN::equals, this::handleForbidden)
                .onStatus(HttpStatus.INTERNAL_SERVER_ERROR::equals, this::handleInternalServerError)
                .onStatus(HttpStatus.UNAUTHORIZED::equals, this::handleUnAuthorized)
                .bodyToMono(RestAPIResponse.class);
    }

    /**
     * Logs error messages with the given log format and status.
     *
     * @param logTemplate Log template
     * @param response    {@link RestAPIResponse} containing the status
     */
    private static void logError(String logTemplate, RestAPIResponse response) {
        log.error(logTemplate, response.getHttpStatus());
    }

    /**
     * Handles HTTP 400 Bad Request response.
     */
    private Mono<? extends Throwable> handleBadRequest(ClientResponse clientResponse) {
        return clientResponse.bodyToMono(RestAPIResponse.class)
                .handle((res, sink) -> logError(LOG_BAD_REQUEST, res));
    }

    /**
     * Handles HTTP 403 Forbidden from the downstream service. The auth service
     * rejects a role assignment the caller may not grant; surfacing it as an
     * {@link AccessDeniedException} lets the API answer 403 instead of 500.
     */
    private Mono<? extends Throwable> handleForbidden(ClientResponse clientResponse) {
        return clientResponse.bodyToMono(RestAPIResponse.class)
                .doOnNext(res -> logError(LOG_FORBIDDEN, res))
                .then(Mono.error(new AccessDeniedException(
                        "The authentication service rejected the request")));
    }

    /**
     * Handles HTTP 204 No Content response.
     */
    private Mono<? extends Throwable> handleNoContent(ClientResponse clientResponse) {
        return clientResponse.bodyToMono(RestAPIResponse.class)
                .handle((res, sink) -> logError(LOG_NO_CONTENT, res));
    }

    /**
     * Handles HTTP 401 Unauthorized response.
     */
    private Mono<? extends Throwable> handleUnAuthorized(ClientResponse clientResponse) {
        return clientResponse.bodyToMono(RestAPIResponse.class)
                .handle((res, sink) -> logError(LOG_UN_AUTHORIZED, res));
    }

    /**
     * Handles HTTP 500 Internal Server Error response.
     */
    private Mono<? extends Throwable> handleInternalServerError(ClientResponse clientResponse) {
        return clientResponse.bodyToMono(RestAPIResponse.class)
                .handle((res, sink) -> logError(LOG_INTERNAL_SERVER_ERROR, res));
    }
}
