package com.medipoint.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.medipoint.controller.*;
import com.medipoint.dto.CustomerRequestDto;
import com.medipoint.dto.EmployeeRequestDto;
import com.medipoint.dto.VendorRequestDto;
import com.medipoint.repository.UserRepository;
import com.medipoint.service.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        CustomerController.class,
        VendorController.class,
        PurchaseController.class,
        ExpiryController.class,
        EmployeeController.class
})
@Import(Phase3SecurityRoleTest.TestSecurityConfig.class)
class Phase3SecurityRoleTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EmployeeService employeeService;

    @TestConfiguration
    @EnableWebSecurity
    @EnableMethodSecurity
    static class TestSecurityConfig {

        @Bean public CustomerService customerService() { return mock(CustomerService.class); }
        @Bean public VendorService vendorService() { return mock(VendorService.class); }
        @Bean public PurchaseService purchaseService() { return mock(PurchaseService.class); }
        @Bean public ExpiryService expiryService() { return mock(ExpiryService.class); }
        @Bean public EmployeeService employeeService() { return mock(EmployeeService.class); }
        @Bean public EmployeeActivityService employeeActivityService() { return mock(EmployeeActivityService.class); }
        @Bean public JwtService jwtService() { return new JwtService(); }
        @Bean public CustomUserDetailsService customUserDetailsService() { return new CustomUserDetailsService(mock(UserRepository.class)); }

        @Bean
        public ObjectMapper objectMapper() {
            ObjectMapper mapper = new ObjectMapper();
            mapper.registerModule(new JavaTimeModule());
            return mapper;
        }

        @Bean
        public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
            http
                .csrf(AbstractHttpConfigurer::disable)
                .exceptionHandling(ex -> ex
                    .authenticationEntryPoint((req, res, e) -> {
                        res.setStatus(401);
                        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                        res.getWriter().write("{\"success\":false,\"errorCode\":\"UNAUTHORIZED\",\"message\":\"Authentication required\"}");
                    })
                    .accessDeniedHandler((req, res, e) -> {
                        res.setStatus(403);
                        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                        res.getWriter().write("{\"success\":false,\"errorCode\":\"FORBIDDEN\",\"message\":\"Access denied\"}");
                    })
                )
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated());
            return http.build();
        }
    }

    @Test
    @DisplayName("Unauthenticated requests to Phase 3 APIs must return 401 Unauthorized")
    void testUnauthenticatedRejected() throws Exception {
        mockMvc.perform(get("/api/v1/customers")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/vendors")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/purchases")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/expiry/summary")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/employees")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "worker@medipoint.com", roles = {"WORKER"})
    @DisplayName("Worker must be blocked (403) from Owner-only Vendor, Purchase, Employee, and Delete endpoints")
    void testWorkerForbiddenFromOwnerOnlyRoutes() throws Exception {
        mockMvc.perform(get("/api/v1/vendors")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/purchases")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/employees")).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/customers/1")).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/expiry/records/1/dispose")).andExpect(status().isForbidden());

        VendorRequestDto vReq = new VendorRequestDto();
        vReq.setName("Test Vendor");
        vReq.setPhone("9999999999");
        mockMvc.perform(post("/api/v1/vendors")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(vReq)))
                .andExpect(status().isForbidden());

        EmployeeRequestDto eReq = new EmployeeRequestDto();
        eReq.setFullName("New Staff");
        eReq.setEmail("staff@medipoint.com");
        eReq.setPhone("8888888888");
        mockMvc.perform(post("/api/v1/employees")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(eReq)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "worker@medipoint.com", roles = {"WORKER"})
    @DisplayName("Worker CAN create customers and view expiry summary")
    void testWorkerAllowedCustomerAndExpiryAccess() throws Exception {
        CustomerRequestDto cReq = new CustomerRequestDto();
        cReq.setName("Walk-in Regular");
        cReq.setPhone("+91 90000 11111");

        mockMvc.perform(post("/api/v1/customers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(cReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/v1/expiry/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @WithMockUser(username = "owner@medipoint.com", roles = {"OWNER"})
    @DisplayName("Owner CAN access employees, vendors, and purchases")
    void testOwnerAllowedPhase3Routes() throws Exception {
        when(employeeService.getEmployees(any(), any(), any())).thenReturn(List.of());
        mockMvc.perform(get("/api/v1/employees"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/v1/vendors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/v1/purchases"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
