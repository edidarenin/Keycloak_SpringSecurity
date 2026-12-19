package com.itm.space.backendresources.service;

import com.itm.space.backendresources.BaseIntegrationTest;
import com.itm.space.backendresources.api.request.UserRequest;
import com.itm.space.backendresources.api.response.UserResponse;
import com.itm.space.backendresources.exception.BackendResourcesException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.RoleMappingResource;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.admin.client.resource.UsersResource;
import org.keycloak.representations.idm.GroupRepresentation;
import org.keycloak.representations.idm.MappingsRepresentation;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;

import javax.ws.rs.WebApplicationException;
import javax.ws.rs.core.Response;
import java.net.URI;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserServiceImplTest extends BaseIntegrationTest {

    @Autowired
    private UserService userService;

    @MockBean
    private Keycloak keycloak;

    private RealmResource realmResource;
    private UsersResource usersResource;

    @BeforeEach
    void setUp() {

        realmResource = mock(RealmResource.class);
        usersResource = mock(UsersResource.class);
        when(keycloak.realm(anyString())).thenReturn(realmResource);
        when(realmResource.users()).thenReturn(usersResource);
    }

    @Test
    void createUser_shouldCreateUserInKeycloak() {

        UserRequest request = new UserRequest("ivan", "ivan@mail.com", "password", "Ivan", "Ivanov");
        Response keycloakResponse = Response
                .created(URI.create("http://localhost:8080/auth/admin/realms/ITM/users/" + UUID.randomUUID()))
                .build();
        when(usersResource.create(any(UserRepresentation.class))).thenReturn(keycloakResponse);

        userService.createUser(request);

        ArgumentCaptor<UserRepresentation> captor = ArgumentCaptor.forClass(UserRepresentation.class);
        verify(usersResource).create(captor.capture());

        UserRepresentation sentUser = captor.getValue();
        assertEquals("ivan", sentUser.getUsername());
        assertEquals("ivan@mail.com", sentUser.getEmail());
        assertEquals("Ivan", sentUser.getFirstName());
        assertEquals("Ivanov", sentUser.getLastName());
        assertTrue(sentUser.isEnabled());
        assertEquals(1, sentUser.getCredentials().size()); // пароль упакован в credentials
    }

    @Test
    void createUser_whenKeycloakFails_shouldThrowBackendResourcesException() {

        UserRequest request = new UserRequest("ivan", "ivan@mail.com", "password", "Ivan", "Ivanov");
        Response error = Response.status(Response.Status.CONFLICT).build();
        when(usersResource.create(any(UserRepresentation.class)))
                .thenThrow(new WebApplicationException(error));


        BackendResourcesException ex = assertThrows(BackendResourcesException.class,
                () -> userService.createUser(request));
        assertEquals(HttpStatus.CONFLICT, ex.getHttpStatus());
    }

    @Test
    void getUserById_shouldReturnUserResponse() {

        UUID id = UUID.randomUUID();
        UserRepresentation user = new UserRepresentation();
        user.setFirstName("Ivan");
        user.setLastName("Ivanov");
        user.setEmail("ivan@mail.com");

        RoleRepresentation role = new RoleRepresentation();
        role.setName("MODERATOR");
        GroupRepresentation group = new GroupRepresentation();
        group.setName("Moderators");

        UserResource userResource = mock(UserResource.class);
        RoleMappingResource roleMappingResource = mock(RoleMappingResource.class);
        MappingsRepresentation mappings = new MappingsRepresentation();
        mappings.setRealmMappings(List.of(role));

        when(usersResource.get(String.valueOf(id))).thenReturn(userResource);
        when(userResource.toRepresentation()).thenReturn(user);
        when(userResource.roles()).thenReturn(roleMappingResource);
        when(roleMappingResource.getAll()).thenReturn(mappings);
        when(userResource.groups()).thenReturn(List.of(group));

        UserResponse response = userService.getUserById(id);

        assertEquals("Ivan", response.getFirstName());
        assertEquals("Ivanov", response.getLastName());
        assertEquals("ivan@mail.com", response.getEmail());
        assertEquals(List.of("MODERATOR"), response.getRoles());
        assertEquals(List.of("Moderators"), response.getGroups());


        verify(usersResource, atLeastOnce()).get(String.valueOf(id));
    }

    @Test
    void getUserById_whenKeycloakFails_shouldThrowBackendResourcesException() {

        UUID id = UUID.randomUUID();
        UserResource userResource = mock(UserResource.class);
        when(usersResource.get(String.valueOf(id))).thenReturn(userResource);
        when(userResource.toRepresentation()).thenThrow(new RuntimeException("Keycloak is down"));

        BackendResourcesException ex = assertThrows(BackendResourcesException.class,
                () -> userService.getUserById(id));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ex.getHttpStatus());
    }
}