package com.makemytrip.demo;

import com.makemytrip.demo.dto.UserSearchRequest;
import com.makemytrip.demo.models.Users;
import com.makemytrip.demo.repositaries.UserRepositary;
import com.makemytrip.demo.repositaries.UserSearchRepositary;
import com.makemytrip.demo.services.JwtService;
import com.mongodb.client.MongoClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountTests {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @MockitoBean
    private MongoClient mongoClient;
    @MockitoBean
    private UserRepositary userRepositary;
    @MockitoBean
    private UserSearchRepositary userSearch;

    private Users asha;

    @BeforeEach
    void setUp() {
        asha = new Users("u1", "Asha", "Patel", "asha@example.com", "secret-hash", "USER", "111");
        when(userRepositary.findById("u1")).thenReturn(Optional.of(asha));
        when(userSearch.updateProfile(any(), any(), any(), any())).thenAnswer(i -> {
            asha.setFirstname(i.getArgument(1));
            asha.setLastname(i.getArgument(2));
            asha.setPhoneNumber(i.getArgument(3));
            return "u1".equals(i.getArgument(0)) ? Optional.of(asha) : Optional.empty();
        });
        when(userSearch.search(any())).thenReturn(List.of(asha));
        when(userSearch.count(any())).thenReturn(21L);
    }

    @Test
    void aUserChangesOnlyTheirNameAndPhone() throws Exception {
        save("""
                {"firstname":"  Aisha ","lastname":" ","phoneNumber":"+91 98765 43210",
                 "email":"other@example.com","role":"ADMIN","id":"u2"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstname").value("Aisha"))
                .andExpect(jsonPath("$.lastname").isEmpty())
                .andExpect(jsonPath("$.phoneNumber").value("+91 98765 43210"))
                .andExpect(jsonPath("$.email").value("asha@example.com"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(content().string(not(containsString("secret-hash"))));
        verify(userSearch).updateProfile("u1", "Aisha", null, "+91 98765 43210");
    }

    @Test
    void wrongProfileDetailsAreExplainedNextToTheField() throws Exception {
        save("{\"firstname\":\" \"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.firstname").value("First name is required"));
        save("{\"firstname\":\"Asha\",\"phoneNumber\":\"call me\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.phoneNumber").exists());
        verify(userSearch, never()).updateProfile(any(), any(), any(), any());
    }

    @Test
    void theProfileNeedsALogin() throws Exception {
        mockMvc.perform(put("/user/me").contentType(MediaType.APPLICATION_JSON).content("{\"firstname\":\"A\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anAdminSeesUsersWithoutPasswords() throws Exception {
        mockMvc.perform(get("/admin/users?search=asha&role=USER&page=1").header("Authorization", token("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].email").value("asha@example.com"))
                .andExpect(jsonPath("$.totalItems").value(21))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(content().string(not(containsString("secret-hash"))))
                .andExpect(content().string(not(containsString("password"))));
        ArgumentCaptor<UserSearchRequest> sent = ArgumentCaptor.forClass(UserSearchRequest.class);
        verify(userSearch).search(sent.capture());
        assertThat(sent.getValue()).isEqualTo(new UserSearchRequest("asha", "USER", 1, 10));
    }

    @Test
    void otherPeopleCannotSeeTheUserList() throws Exception {
        mockMvc.perform(get("/admin/users")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/admin/users").header("Authorization", token("USER"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/users?role=BOSS").header("Authorization", token("ADMIN")))
                .andExpect(status().isBadRequest());
        verify(userSearch, never()).search(any());
    }

    private org.springframework.test.web.servlet.ResultActions save(String body) throws Exception {
        return mockMvc.perform(put("/user/me").header("Authorization", token("USER"))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String token(String role) {
        return "Bearer " + jwtService.generateToken(new Users("u1", "Asha", "Patel", "asha@example.com", "x", role, null));
    }
}
