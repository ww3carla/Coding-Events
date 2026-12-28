package com.ww3carla.coding_events;

import com.ww3carla.coding_events.data.EventCategoryRepository;
import com.ww3carla.coding_events.data.EventRepository;
import com.ww3carla.coding_events.models.Event;
import com.ww3carla.coding_events.models.EventCategory;
import com.ww3carla.coding_events.models.EventDetails;
import com.ww3carla.coding_events.models.Role;
import com.ww3carla.coding_events.models.User;
import com.ww3carla.coding_events.repository.RoleRepository;
import com.ww3carla.coding_events.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs the whole application on an in-memory database that starts empty. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PagesAndFormsTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private EventRepository eventRepository;
    @Autowired
    private EventCategoryRepository eventCategoryRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void rolesAreCreatedAtStartup() {
        assertThat(roleRepository.findAll()).extracting(Role::getRole)
                .containsExactlyInAnyOrder("USER", "DEVELOPER", "ADMIN");
    }

    @Test
    void registrationCreatesAUserAccountAndShowsSuccess() throws Exception {
        mockMvc.perform(registration("ana", "ana@example.com", "long-password"))
                .andExpect(redirectedUrl("/register?registrationSuccess=Success"));

        User saved = userRepository.findByUsername("ana").orElseThrow();
        assertThat(saved.getRoles()).extracting(Role::getRole).containsExactly("USER");
        assertThat(passwordEncoder.matches("long-password", saved.getPassword())).isTrue();

        mockMvc.perform(get("/register").param("registrationSuccess", "Success"))
                .andExpect(content().string(containsString("Operation performed successfully")));
    }

    @Test
    void registrationRejectsDuplicatesAndInvalidData() throws Exception {
        mockMvc.perform(registration("ana", "ana@example.com", "long-password"));

        mockMvc.perform(registration("ana", "other@example.com", "long-password"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Username is already taken")));
        mockMvc.perform(registration("other", "ana@example.com", "long-password"))
                .andExpect(content().string(containsString("Email is already registered")));
        mockMvc.perform(registration("other", "not-an-email", "short"))
                .andExpect(content().string(containsString("Invalid email")))
                .andExpect(content().string(containsString("Password must be between 8 and 72 characters")));

        assertThat(userRepository.count()).isEqualTo(1);
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void singleUserAndRolePagesWork() throws Exception {
        mockMvc.perform(registration("ana", "ana@example.com", "long-password"));
        Integer userId = userRepository.findByUsername("ana").orElseThrow().getId();
        Integer roleId = roleRepository.findByRole("DEVELOPER").getId();

        mockMvc.perform(get("/users/" + userId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ana@example.com")));
        mockMvc.perform(get("/roles/" + roleId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("DEVELOPER")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/users/999999", "/roles/999999", "/events/detail?eventId=999999", "/events/add-tag?eventId=999999"})
    @WithMockUser(authorities = "ADMIN")
    void missingItemsReturnNotFound(String url) throws Exception {
        mockMvc.perform(get(url)).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(authorities = "DEVELOPER")
    void invalidEventKeepsTheCategoryList() throws Exception {
        eventCategoryRepository.save(new EventCategory("Workshop"));

        mockMvc.perform(post("/events/create").with(csrf()).param("name", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Workshop")));
    }

    @Test
    @WithMockUser(authorities = "DEVELOPER")
    void addingNoTagReturnsToTheSameEvent() throws Exception {
        Event event = savedEvent();

        mockMvc.perform(post("/events/add-tag").with(csrf()).param("event", "" + event.getId()))
                .andExpect(redirectedUrl("/events/add-tag?eventId=" + event.getId()));
    }

    @Test
    @WithMockUser(authorities = "USER")
    void userDoesNotSeeTheAddTagLink() throws Exception {
        mockMvc.perform(get("/events/detail").param("eventId", "" + savedEvent().getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Add Tag"))));
    }

    private Event savedEvent() {
        Event event = new Event("Java Meetup", eventCategoryRepository.save(new EventCategory("Meetup")));
        event.setEventDetails(new EventDetails("Spring", "contact@example.com"));
        return eventRepository.save(event);
    }

    private MockHttpServletRequestBuilder registration(String username, String email, String password) {
        return post("/createUser").with(csrf())
                .param("username", username)
                .param("emailAddress", email)
                .param("password", password)
                .param("firstName", "Ana")
                .param("lastName", "Pop");
    }
}
