package com.devtalles.rental.security;

import com.devtalles.rental.TestcontainersConfiguration;
import com.devtalles.rental.rental.repository.RentalRepository;
import com.devtalles.rental.shared.security.Roles;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Sql("/db/clean.sql")
class SecurityScenarioTests {

	private static final String EQUIPMENT_REQUEST = """
		{
			"name": "Taladro",
			"serial": "TAL-001",
			"dailyRate": 25.50
		}
		""";
	private static final String EXPIRED_TOKEN = "expired-token";
	private static final String MODIFIED_TOKEN = "modified-token";
	private static final String BEARER_PREFIX = "Bearer ";
	private static final String AUTHENTICATION_ERROR_MESSAGE = "Se necesita un token válido";
	private static final String ACCESS_DENIED_ERROR_MESSAGE = "No tiene permiso para esta operación";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private RentalRepository rentalRepository;

	@MockitoBean
	private JwtDecoder jwtDecoder;

	@Test
	@DisplayName("E1: Listar equipos como administrador responde 200")
	void listingEquipmentAsAdminReturns200() throws Exception {
		createEquipment()
			.andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/equipment").with(adminToken()))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.length()").value(1))
			.andExpect(jsonPath("$[0].name").value("Taladro"));
	}

	@Test
	@DisplayName("E2: Listar equipos como cliente responde 200")
	void listingEquipmentAsCustomerReturns200() throws Exception {
		createEquipment()
			.andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/equipment").with(customerToken()))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.length()").value(1))
			.andExpect(jsonPath("$[0].name").value("Taladro"));
	}

	@Test
	@DisplayName("E3: Consultar un equipo como administrador responde 200")
	void findingEquipmentAsAdminReturns200() throws Exception {
		createEquipment()
			.andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/equipment/{id}", 1).with(adminToken()))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.id").value(1))
			.andExpect(jsonPath("$.name").value("Taladro"))
			.andExpect(jsonPath("$.serial").value("TAL-001"));
	}

	@Test
	@DisplayName("E4: Consultar un equipo como cliente responde 200")
	void findingEquipmentAsCustomerReturns200() throws Exception {
		createEquipment()
			.andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/equipment/{id}", 1).with(customerToken()))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.id").value(1))
			.andExpect(jsonPath("$.name").value("Taladro"))
			.andExpect(jsonPath("$.serial").value("TAL-001"));
	}

	@Test
	@DisplayName("E5: Dar de alta un equipo como administrador responde 201")
	void creatingEquipmentAsAdminReturns201() throws Exception {
		createEquipment()
			.andExpect(status().isCreated())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.id").value(1))
			.andExpect(jsonPath("$.name").value("Taladro"))
			.andExpect(jsonPath("$.serial").value("TAL-001"));

		mockMvc.perform(get("/api/v1/equipment").with(adminToken()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(1));
	}

	@Test
	@DisplayName("E6: Alquilar un equipo como administrador responde 201")
	void rentingEquipmentAsAdminReturns201() throws Exception {
		createEquipment()
			.andExpect(status().isCreated());
		LocalDate startDate = LocalDate.now().plusDays(1);
		LocalDate endDate = startDate.plusDays(2);

		createRental(rentalRequest(1L, startDate, endDate))
			.andExpect(status().isCreated())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.id").value(1))
			.andExpect(jsonPath("$.equipmentId").value(1))
			.andExpect(jsonPath("$.startDate").value(startDate.toString()))
			.andExpect(jsonPath("$.endDate").value(endDate.toString()));

		assertThat(rentalRepository.count()).isEqualTo(1);
	}

	@Test
	@DisplayName("E7: Rechazar un pedido sin token responde 401")
	void listingEquipmentWithoutTokenReturns401() throws Exception {
		createEquipment()
			.andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/equipment"))
			.andExpect(status().isUnauthorized())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(401))
			.andExpect(jsonPath("$.detail").value(AUTHENTICATION_ERROR_MESSAGE));
	}

	@Test
	@DisplayName("E8: Rechazar un pedido con un token vencido responde 401")
	void findingEquipmentWithExpiredTokenReturns401() throws Exception {
		when(jwtDecoder.decode(EXPIRED_TOKEN)).thenThrow(new BadJwtException("Token vencido"));
		createEquipment()
			.andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/equipment/{id}", 1)
			.header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + EXPIRED_TOKEN))
			.andExpect(status().isUnauthorized())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(401))
			.andExpect(jsonPath("$.detail").value(AUTHENTICATION_ERROR_MESSAGE));

		verify(jwtDecoder).decode(EXPIRED_TOKEN);
	}

	@Test
	@DisplayName("E9: Rechazar un pedido con un token modificado responde 401")
	void creatingEquipmentWithModifiedTokenReturns401() throws Exception {
		when(jwtDecoder.decode(MODIFIED_TOKEN)).thenThrow(new BadJwtException("Firma inválida"));

		mockMvc.perform(post("/api/v1/equipment")
			.header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + MODIFIED_TOKEN)
			.contentType(MediaType.APPLICATION_JSON)
			.content(EQUIPMENT_REQUEST))
			.andExpect(status().isUnauthorized())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(401))
			.andExpect(jsonPath("$.detail").value(AUTHENTICATION_ERROR_MESSAGE));

		mockMvc.perform(get("/api/v1/equipment").with(adminToken()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$").isEmpty());
		verify(jwtDecoder).decode(MODIFIED_TOKEN);
	}

	@Test
	@DisplayName("E10: Rechazar un alta de equipo como cliente responde 403")
	void creatingEquipmentAsCustomerReturns403() throws Exception {
		mockMvc.perform(post("/api/v1/equipment")
			.with(customerToken())
			.contentType(MediaType.APPLICATION_JSON)
			.content(EQUIPMENT_REQUEST))
			.andExpect(status().isForbidden())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(403))
			.andExpect(jsonPath("$.detail").value(ACCESS_DENIED_ERROR_MESSAGE));

		mockMvc.perform(get("/api/v1/equipment").with(adminToken()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$").isEmpty());
	}

	@Test
	@DisplayName("E11: Rechazar un alquiler como cliente responde 403")
	void rentingEquipmentAsCustomerReturns403() throws Exception {
		createEquipment()
			.andExpect(status().isCreated());
		LocalDate startDate = LocalDate.now().plusDays(1);
		LocalDate endDate = startDate.plusDays(2);

		mockMvc.perform(post("/api/v1/rentals")
			.with(customerToken())
			.contentType(MediaType.APPLICATION_JSON)
			.content(rentalRequest(1L, startDate, endDate)))
			.andExpect(status().isForbidden())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(403))
			.andExpect(jsonPath("$.detail").value(ACCESS_DENIED_ERROR_MESSAGE));

		assertThat(rentalRepository.count()).isZero();
	}

	private ResultActions createEquipment() throws Exception {
		return mockMvc.perform(post("/api/v1/equipment")
			.with(adminToken())
			.contentType(MediaType.APPLICATION_JSON)
			.content(EQUIPMENT_REQUEST));
	}

	private ResultActions createRental(String request) throws Exception {
		return mockMvc.perform(post("/api/v1/rentals")
			.with(adminToken())
			.contentType(MediaType.APPLICATION_JSON)
			.content(request));
	}

	private String rentalRequest(Long equipmentId, LocalDate startDate, LocalDate endDate) {
		return """
			{
				"equipmentId": %d,
				"startDate": "%s",
				"endDate": "%s"
			}
			""".formatted(equipmentId, startDate, endDate);
	}

	private JwtRequestPostProcessor adminToken() {
		return jwt().authorities(new SimpleGrantedAuthority(Roles.ADMIN_AUTHORITY));
	}

	private JwtRequestPostProcessor customerToken() {
		return jwt().authorities(new SimpleGrantedAuthority(Roles.CUSTOMER_AUTHORITY));
	}
}
