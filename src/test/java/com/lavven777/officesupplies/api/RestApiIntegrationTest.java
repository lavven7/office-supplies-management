package com.lavven777.officesupplies.api;

import com.lavven777.officesupplies.domain.item.entity.Item;
import com.lavven777.officesupplies.domain.item.repository.ItemRepository;
import com.lavven777.officesupplies.domain.itemrequest.service.ItemRequestService;
import com.lavven777.officesupplies.domain.user.entity.User;
import com.lavven777.officesupplies.domain.user.repository.UserRepository;
import com.lavven777.officesupplies.global.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.jpa.open-in-view=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RestApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ItemRepository items;
    @Autowired UserRepository users;
    @Autowired ItemRequestService requests;
    @Autowired PasswordEncoder passwords;
    private Item item;
    private CustomUserDetails principal;

    @BeforeEach
    void setup() {
        item = items.save(Item.builder().name("Paper").currentStock(10).minimumStock(2).build());
        principal = new CustomUserDetails(users.save(User.builder().employeeNumber("API001")
                .name("Tester").email("api@test.local").password(passwords.encode("test-password")).build()));
    }

    @Test
    void unauthenticatedReturnsJson() throws Exception {
        mvc.perform(get("/api/items")).andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void listAndNotFoundReturnJson() throws Exception {
        mvc.perform(get("/api/items").with(user(principal))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Paper"));
        mvc.perform(get("/api/items/999999").with(user(principal))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ITEM_NOT_FOUND"));
    }

    @Test
    void adminCanCreateAndUserCannot() throws Exception {
        String body = """
                {"name":"Pen","currentStock":5,"minimumStock":1}
                """;
        mvc.perform(post("/api/items").with(user("admin").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.name").value("Pen"));
        mvc.perform(post("/api/items").with(user(principal)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void validationAndMalformedJsonReturn400() throws Exception {
        mvc.perform(post("/api/items").with(user("admin").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\",\"currentStock\":-1}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mvc.perform(post("/api/requests").with(user(principal)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest()).andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    void createRequestAndPreventOtherUsersAccess() throws Exception {
        mvc.perform(post("/api/requests").with(user(principal)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"itemId\":" + item.getId() + ",\"quantity\":2}"))
                .andExpect(status().isCreated()).andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.details[0].itemName").value("Paper"))
                .andExpect(jsonPath("$.requester.password").doesNotExist());
        var other = users.save(User.builder().employeeNumber("API002").name("Other")
                .email("other@test.local").password("unused").build());
        var request = requests.createRequest(other.getId(), item.getId(), 1);
        mvc.perform(get("/api/requests/" + request.getId()).with(user(principal)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("UNAUTHORIZED_REQUEST_ACCESS"));
        mvc.perform(get("/api/requests").with(user(principal)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void mutationsRequireCsrfAndApprovalRequiresAdmin() throws Exception {
        mvc.perform(post("/api/requests").with(user(principal)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"itemId\":" + item.getId() + ",\"quantity\":1}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/requests/1/approval").with(user(principal)).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginAndLogoutUseJsonApiStatusCodes() throws Exception {
        mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString());
        mvc.perform(post("/api/auth/login").with(csrf())
                .param("email", "api@test.local").param("password", "wrong"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        var login = mvc.perform(post("/api/auth/login").with(csrf())
                .param("email", "api@test.local").param("password", "test-password"))
                .andExpect(status().isNoContent()).andReturn();
        var session = (org.springframework.mock.web.MockHttpSession) login.getRequest().getSession(false);
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("api@test.local"))
                .andExpect(jsonPath("$.password").doesNotExist());
        mvc.perform(post("/api/auth/logout").session(session).with(csrf())).andExpect(status().isNoContent());
    }

    @Test
    void webPagesStillRender() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk()).andExpect(view().name("login"));
        mvc.perform(get("/items").with(user(principal))).andExpect(status().isOk()).andExpect(view().name("items/list"));
        mvc.perform(get("/items/999999").with(user(principal))).andExpect(status().isNotFound())
                .andExpect(view().name("error/business-error"));
    }
}
