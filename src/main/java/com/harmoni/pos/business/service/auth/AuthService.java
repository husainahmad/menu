package com.harmoni.pos.business.service.auth;

import com.harmoni.pos.business.service.rest.RestClientService;
import com.harmoni.pos.config.AuthUrlProperties;
import com.harmoni.pos.menu.model.dto.UserDto;
import com.harmoni.pos.menu.model.dto.edit.UserEditDto;
import lombok.RequiredArgsConstructor;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.io.Serializable;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Service class for handling authentication-related operations such as
 * user registration, deletion, and updates via external REST APIs.
 * <p>
 * This service acts as a bridge between internal components and external
 * authentication endpoints.
 * </p>
 */
@RequiredArgsConstructor
@Service
@Slf4j
public class AuthService implements Serializable {

    private final RestClientService restClientService;
    private final AuthUrlProperties authUrlProperties;

    /**
     * Resolves the auth user ids whose assignments match the role/scope filter.
     *
     * @param token     JWT token for authentication
     * @param roleId    optional role id
     * @param scopeType optional scope type
     * @return the matching auth user ids, never {@code null}
     */
    public List<Long> findUserIds(String token, Integer roleId, String scopeType) {
        String url = authUrlProperties.getUserIds()
                + "?roleId=" + (roleId == null ? "" : roleId)
                + "&scopeType=" + (scopeType == null ? "" : scopeType);
        List<Object> rows = restClientService
                .getData(token, url, new TypeReference<List<Object>>() { })
                .blockOptional(Duration.ofSeconds(10))
                .orElse(List.of());
        List<Long> ids = new ArrayList<>();
        for (Object row : rows) {
            if (row instanceof Number number) {
                ids.add(number.longValue());
            }
        }
        return ids;
    }

    /**
     * Sends a POST request to the external authentication service to register a new user.
     *
     * @param token    JWT token for authentication
     * @param userDto  the user data to register
     * @return the created authentication user id, or {@code 0} when registration failed
     */
    public Integer create(String token, UserDto userDto) {
        return restClientService.postData(token, authUrlProperties.getRegister(), Mono.just(userDto),
                        UserDto.class, new TypeReference<Integer>() { })
                .blockOptional(Duration.ofSeconds(10))
                .orElse(0);
    }

    /**
     * Sends a DELETE request to the external authentication service to remove a user by username.
     *
     * @param token    JWT token for authentication
     * @param username the username of the user to delete
     * @return the HTTP status code returned by the external service
     */
    public int delete(String token, String username) {
        return restClientService.deleteStatus(token,
                        authUrlProperties.getDelete().concat("/").concat(username))
                .blockOptional(Duration.ofSeconds(10))
                .orElse(0);
    }

    /**
     * Sends a PUT request to the external authentication service to update a user's information.
     *
     * @param token       JWT token for authentication
     * @param userEditDto the user data to update
     * @return the HTTP status code returned by the external service
     */
    public int update(String token, UserEditDto userEditDto) {
        return restClientService.putStatus(token,
                        authUrlProperties.getUpdate().concat("/").concat(userEditDto.getUsername()),
                        Mono.just(userEditDto), UserEditDto.class)
                .blockOptional(Duration.ofSeconds(10))
                .orElse(0);
    }
}
