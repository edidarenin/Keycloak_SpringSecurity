package com.itm.space.backendresources.controller;

import com.itm.space.backendresources.BaseIntegrationTest;
import com.itm.space.backendresources.api.request.UserRequest;
import com.itm.space.backendresources.api.response.UserResponse;
import com.itm.space.backendresources.exception.BackendResourcesException;
import com.itm.space.backendresources.service.UserService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.security.test.context.support.WithMockUser;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserControllerIntegrationTest extends BaseIntegrationTest {

    @MockBean
    private UserService userService;

    @Test
    @WithMockUser(username = "moderator", roles = "MODERATOR")
    void create_shouldReturnOkAndCallService() throws Exception {
        UserRequest request = new UserRequest(
                "ivan", "ivan@mail.com", "password", "Ivan", "Ivanov"
        );

        mvc.perform(requestWithContent(post("/api/users"), request))
                .andExpect(status().isOk());

        ArgumentCaptor<UserRequest> captor = ArgumentCaptor.forClass(UserRequest.class);
        verify(userService).createUser(captor.capture());

        UserRequest sent = captor.getValue();
        assertEquals("ivan", sent.getUsername());
        assertEquals("ivan@mail.com", sent.getEmail());
        assertEquals("password", sent.getPassword());
        assertEquals("Ivan", sent.getFirstName());
        assertEquals("Ivanov", sent.getLastName());
    }

    @Test
    @WithMockUser(username = "moderator", roles = "MODERATOR")
    void create_whenRequestInvalid_shouldReturnBadRequestWithFieldErrors() throws Exception {
        UserRequest request = new UserRequest(
                "i", "not-an-email", "123", "", ""
        );

        mvc.perform(requestWithContent(post("/api/users"), request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.username")
                        .value("Username should be between 2 and 30 characters long"))
                .andExpect(jsonPath("$.email")
                        .value("Email should be valid"))
                .andExpect(jsonPath("$.password")
                        .value("Password should be greater than 4 characters long"))
                .andExpect(jsonPath("$.firstName")
                        .value("must not be blank"))
                .andExpect(jsonPath("$.lastName")
                        .value("must not be blank"));
    }

    @Test
    void create_withoutAuthentication_shouldReturnUnauthorized() throws Exception {
        UserRequest request = new UserRequest(
                "ivan", "ivan@mail.com", "password", "Ivan", "Ivanov"
        );

        mvc.perform(requestWithContent(post("/api/users"), request))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "user", roles = "USER")
    void create_withoutModeratorRole_shouldReturnForbidden() throws Exception {
        UserRequest request = new UserRequest(
                "ivan", "ivan@mail.com", "password", "Ivan", "Ivanov"
        );

        mvc.perform(requestWithContent(post("/api/users"), request))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "moderator", roles = "MODERATOR")
    void getUserById_shouldReturnUserResponse() throws Exception {
        UUID id = UUID.randomUUID();
        UserResponse response = new UserResponse(
                "Ivan",
                "Ivanov",
                "ivan@mail.com",
                List.of("MODERATOR"),
                List.of("Moderators")
        );

        when(userService.getUserById(id)).thenReturn(response);

        mvc.perform(get("/api/users/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Ivan"))
                .andExpect(jsonPath("$.lastName").value("Ivanov"))
                .andExpect(jsonPath("$.email").value("ivan@mail.com"))
                .andExpect(jsonPath("$.roles[0]").value("MODERATOR"))
                .andExpect(jsonPath("$.groups[0]").value("Moderators"));

        verify(userService).getUserById(id);
    }

    @Test
    @WithMockUser(username = "moderator", roles = "MODERATOR")
    void getUserById_whenServiceThrows_shouldReturnExceptionStatusAndMessage() throws Exception {
        UUID id = UUID.randomUUID();
        when(userService.getUserById(id))
                .thenThrow(new BackendResourcesException("User not found", HttpStatus.NOT_FOUND));

        mvc.perform(get("/api/users/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(content().string("User not found"));
    }

    @Test
    @WithMockUser(username = "moderator", roles = "MODERATOR")
    void hello_shouldReturnAuthenticatedUserName() throws Exception {
        mvc.perform(get("/api/users/hello"))
                .andExpect(status().isOk())
                .andExpect(content().string("moderator"));
    }
}