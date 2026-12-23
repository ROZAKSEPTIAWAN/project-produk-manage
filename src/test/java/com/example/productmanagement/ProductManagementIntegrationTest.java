package com.example.productmanagement;

import com.example.productmanagement.entity.AppUser;
import com.example.productmanagement.repository.ProductRepository;
import com.example.productmanagement.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:product_test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class ProductManagementIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    UserRepository userRepository;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    CacheManager cacheManager;

    @Test
    void authAndProductLifecycle() throws Exception {
        verifyUnauthenticatedAccess();
        registerUser();
        MockHttpSession session = login();
        verifyProductLifecycle(session);
        logout(session);
    }

    private void verifyUnauthenticatedAccess() throws Exception {
        mvc.perform(get("/api/products"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/products"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"));
        mvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"));
        mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    private void registerUser() throws Exception {
        String register = "{\"username\":\"Reviewer\",\"password\":\"test-password\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(register))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(register))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("reviewer"));
        AppUser user = userRepository.findByUsername("reviewer").orElseThrow();
        assertThat(user.getPasswordHash()).isNotEqualTo("test-password");
        assertThat(passwordEncoder.matches("test-password", user.getPasswordHash())).isTrue();
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(register))
                .andExpect(status().isConflict());
    }

    private MockHttpSession login() throws Exception {
        mvc.perform(post("/api/auth/login").with(csrf()).param("username", "reviewer").param("password", "incorrect"))
                .andExpect(status().isUnauthorized());
        MvcResult login = mvc.perform(post("/api/auth/login").with(csrf()).param("username", "Reviewer")
                        .param("password", "test-password"))
                .andExpect(status().isOk()).andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        assertThat(session).isNotNull();
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("reviewer"));
        mvc.perform(get("/products").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("products"))
                .andExpect(model().attribute("username", "reviewer"));
        mvc.perform(get("/login").session(session))
                .andExpect(status().is3xxRedirection());

        return session;
    }

    private void verifyProductLifecycle(MockHttpSession session) throws Exception {
        int coffeeId = createProduct(session, "Coffee beans", "Floral", "25.50");
        int teaId = createProduct(session, "Tea", "Green", "12.00");
        int cocoaId = createProduct(session, "100% Cocoa", "", "30.00");
        mvc.perform(get("/api/products/" + coffeeId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(25.50));
        assertThat(cacheManager.getCache("product").get(coffeeId)).isNotNull();

        MvcResult match = mvc.perform(get("/api/products").session(session).param("name", "COFFEE")
                        .param("minPrice", "20").param("maxPrice", "25.50"))
                .andExpect(request().asyncStarted()).andReturn();
        mvc.perform(asyncDispatch(match))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(coffeeId));

        MvcResult literal = mvc.perform(get("/api/products").session(session).param("name", "%"))
                .andExpect(request().asyncStarted()).andReturn();
        mvc.perform(asyncDispatch(literal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(cocoaId));

        MvcResult invalidRange = mvc.perform(get("/api/products").session(session)
                        .param("minPrice", "100").param("maxPrice", "10"))
                .andExpect(request().asyncStarted()).andReturn();
        mvc.perform(asyncDispatch(invalidRange))
                .andExpect(status().isBadRequest());

        mvc.perform(put("/api/products/" + coffeeId).session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Updated Coffee\",\"description\":\"Fresh\",\"price\":32.50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(32.50));
        mvc.perform(get("/api/products/" + coffeeId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Coffee"));
        MvcResult oldSearch = mvc.perform(get("/api/products").session(session).param("name", "COFFEE")
                        .param("minPrice", "20").param("maxPrice", "25.50"))
                .andExpect(request().asyncStarted()).andReturn();
        mvc.perform(asyncDispatch(oldSearch))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mvc.perform(delete("/api/products/" + teaId).session(session).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/products/" + teaId).session(session))
                .andExpect(status().isNotFound());
        assertThat(productRepository.count()).isEqualTo(2);
    }

    private void logout(MockHttpSession session) throws Exception {
        mvc.perform(post("/api/auth/logout").session(session).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/products"))
                .andExpect(status().isUnauthorized());
    }

    private int createProduct(MockHttpSession session, String name, String description, String price) throws Exception {
        String json = mapper.writeValueAsString(Map.of(
                "name", name,
                "description", description,
                "price", price
        ));
        MvcResult result = mvc.perform(post("/api/products").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdAt").isNotEmpty()).andReturn();
        JsonNode data = mapper.readTree(result.getResponse().getContentAsString());
        return data.get("id").asInt();
    }
}
