package com.ww3carla.coding_events.config;

import com.ww3carla.coding_events.data.EventCategoryRepository;
import com.ww3carla.coding_events.data.EventRepository;
import com.ww3carla.coding_events.data.TagRepository;
import com.ww3carla.coding_events.models.dto.RoleDto;
import com.ww3carla.coding_events.models.dto.UserDto;
import com.ww3carla.coding_events.repository.UserRepository;
import com.ww3carla.coding_events.service.RoleService;
import com.ww3carla.coding_events.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Checks every route of the application against every role. */
@WebMvcTest
@Import(SecurityConfig.class)
class SecurityConfigTest {

    enum Caller { ANONYMOUS, USER, DEVELOPER, ADMIN }

    private static final Set<Caller> EVERYONE = EnumSet.allOf(Caller.class);
    private static final Set<Caller> LOGGED_IN = EnumSet.of(Caller.USER, Caller.DEVELOPER, Caller.ADMIN);
    private static final Set<Caller> EDITORS = EnumSet.of(Caller.DEVELOPER, Caller.ADMIN);
    private static final Set<Caller> ADMIN_ONLY = EnumSet.of(Caller.ADMIN);

    /** A route as declared in the controller, a concrete URL for it, and who may call it. */
    record Route(HttpMethod method, String pattern, String url, Set<Caller> allowed) {
        String key() {
            return method + " " + pattern;
        }
    }

    private static Route get(String path, Set<Caller> allowed) {
        return new Route(HttpMethod.GET, path, path, allowed);
    }

    private static Route postTo(String path, Set<Caller> allowed) {
        return new Route(HttpMethod.POST, path, path, allowed);
    }

    private static final List<Route> ROUTES = List.of(
            get("/", EVERYONE),
            get("/login", EVERYONE),
            get("/login-error", EVERYONE),
            get("/register", EVERYONE),
            postTo("/createUser", EVERYONE),

            get("/events", LOGGED_IN),
            get("/events/", LOGGED_IN),
            new Route(HttpMethod.GET, "/events/detail", "/events/detail?eventId=1", LOGGED_IN),
            get("/categories", LOGGED_IN),
            get("/tags", LOGGED_IN),

            get("/events/create", EDITORS),
            postTo("/events/create", EDITORS),
            get("/events/delete", EDITORS),
            postTo("/events/delete", EDITORS),
            new Route(HttpMethod.GET, "/events/add-tag", "/events/add-tag?eventId=1", EDITORS),
            postTo("/events/add-tag", EDITORS),
            get("/users", EDITORS),
            new Route(HttpMethod.GET, "/users/{id}", "/users/1", EDITORS),

            get("/categories/create", ADMIN_ONLY),
            postTo("/categories/create", ADMIN_ONLY),
            get("/tags/create", ADMIN_ONLY),
            postTo("/tags/create", ADMIN_ONLY),
            get("/roles", ADMIN_ONLY),
            new Route(HttpMethod.GET, "/roles/{id}", "/roles/1", ADMIN_ONLY)
    );

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @MockitoBean
    private EventRepository eventRepository;
    @MockitoBean
    private EventCategoryRepository eventCategoryRepository;
    @MockitoBean
    private TagRepository tagRepository;
    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private UserService userService;
    @MockitoBean
    private RoleService roleService;

    @BeforeEach
    void setUp() {
        when(userService.getLoginUser()).thenReturn(
                new UserDto("test", List.of(), "Test", "User", "test@example.com"));
        when(userService.getUserById(anyInt())).thenReturn(
                new UserDto("test", List.of(), "Test", "User", "test@example.com"));
        when(roleService.getRoleById(anyInt())).thenReturn(new RoleDto("USER"));
    }

    static Stream<Arguments> everyRouteAndCaller() {
        return ROUTES.stream().flatMap(route ->
                Arrays.stream(Caller.values()).map(caller ->
                        Arguments.of(caller, route.key(), route)));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("everyRouteAndCaller")
    void enforcesAccessRules(Caller caller, String name, Route route) throws Exception {
        boolean denied = isDenied(caller, request(route.method(), route.url()));

        assertThat(denied).isEqualTo(!route.allowed().contains(caller));
    }

    @Test
    void everyControllerRouteIsCoveredByTheTable() {
        Set<String> declared = handlerMapping.getHandlerMethods().entrySet().stream()
                .filter(entry -> entry.getValue().getBeanType().getPackageName()
                        .startsWith("com.ww3carla.coding_events"))
                .flatMap(entry -> entry.getKey().getMethodsCondition().getMethods().stream()
                        .flatMap(method -> entry.getKey().getPatternValues().stream()
                                .map(pattern -> method + " " + pattern)))
                .collect(Collectors.toCollection(TreeSet::new));

        assertThat(ROUTES.stream().map(Route::key)).containsExactlyInAnyOrderElementsOf(declared);
    }

    @Test
    void userCannotCreateAnEvent() throws Exception {
        mockMvc.perform(validEvent(Caller.USER)).andExpect(status().isForbidden());

        verify(eventRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = Caller.class, names = {"DEVELOPER", "ADMIN"})
    void editorsCanCreateAnEvent(Caller caller) throws Exception {
        mockMvc.perform(validEvent(caller)).andExpect(redirectedUrl("/events"));

        verify(eventRepository).save(any());
    }

    @Test
    void userCannotDeleteAnEvent() throws Exception {
        mockMvc.perform(as(Caller.USER, post("/events/delete").param("eventIds", "1")))
                .andExpect(status().isForbidden());

        verify(eventRepository, never()).deleteById(anyInt());
    }

    @Test
    void headRequestsFollowTheSameRulesAsGet() throws Exception {
        assertThat(isDenied(Caller.USER, head("/users"))).isTrue();
        assertThat(isDenied(Caller.USER, head("/events/create"))).isTrue();
        assertThat(isDenied(Caller.ADMIN, head("/users"))).isFalse();
    }

    @Test
    void unknownRoutesAreDeniedEvenForAdmin() throws Exception {
        assertThat(isDenied(Caller.ADMIN, request(HttpMethod.GET, "/not-configured"))).isTrue();
    }

    @Test
    void postWithoutCsrfTokenIsRejected() throws Exception {
        mockMvc.perform(post("/events/create").with(user("test")
                        .authorities(new SimpleGrantedAuthority("ADMIN"))))
                .andExpect(status().isForbidden());

        verify(eventRepository, never()).save(any());
    }

    private MockHttpServletRequestBuilder validEvent(Caller caller) {
        return as(caller, post("/events/create")
                .param("name", "Java Meetup")
                .param("eventDetails.description", "Spring Security")
                .param("eventDetails.contactEmail", "contact@example.com")
                .param("eventCategory.name", "Meetup"));
    }

    private MockHttpServletRequestBuilder as(Caller caller, MockHttpServletRequestBuilder request) {
        request.with(csrf());
        if (caller != Caller.ANONYMOUS) {
            request.with(user("test").authorities(new SimpleGrantedAuthority(caller.name())));
        }
        return request;
    }

    /** Denied means 403 for a logged-in user, or a redirect to the login page for an anonymous one. */
    private boolean isDenied(Caller caller, MockHttpServletRequestBuilder request) throws Exception {
        MockHttpServletResponse response = mockMvc.perform(as(caller, request)).andReturn().getResponse();
        String location = response.getRedirectedUrl();
        return response.getStatus() == 403 || (location != null && location.endsWith("/login"));
    }
}
