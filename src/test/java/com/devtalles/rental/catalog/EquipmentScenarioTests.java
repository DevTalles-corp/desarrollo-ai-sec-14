package com.devtalles.rental.catalog;

import com.devtalles.rental.TestcontainersConfiguration;
import com.devtalles.rental.catalog.repository.EquipmentRepository;
import com.devtalles.rental.shared.security.Roles;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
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
class EquipmentScenarioTests {

	private static final String EQUIPMENT_REQUEST = """
		{
			"name": "Taladro",
			"serial": "TAL-001",
			"dailyRate": 25.50
		}
		""";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private EquipmentRepository equipmentRepository;

	@MockitoBean
	private JwtDecoder jwtDecoder;

	@Test
	@DisplayName("E1: Dar de alta un equipo responde 201")
	void creatingEquipmentReturns201() throws Exception {
		createEquipment(EQUIPMENT_REQUEST)
			.andExpect(status().isCreated())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.name").value("Taladro"))
			.andExpect(jsonPath("$.serial").value("TAL-001"))
			.andExpect(jsonPath("$.dailyRate").value(25.50))
			.andExpect(jsonPath("$.status").value("AVAILABLE"));

		assertThat(equipmentRepository.count()).isEqualTo(1);
	}

	@Test
	@DisplayName("E2: Rechazar un número de serie duplicado responde 409")
	void creatingEquipmentWithDuplicateSerialReturns409() throws Exception {
		createEquipment(EQUIPMENT_REQUEST)
			.andExpect(status().isCreated());

		createEquipment(EQUIPMENT_REQUEST)
			.andExpect(status().isConflict())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(409))
			.andExpect(jsonPath("$.detail").value("Ya existe un equipo con el número de serie TAL-001"));

		assertThat(equipmentRepository.count()).isEqualTo(1);
	}

	@Test
	@DisplayName("E7: Rechazar un alta sin nombre responde 400")
	void creatingEquipmentWithoutNameReturns400() throws Exception {
		String request = """
			{
				"name": "",
				"serial": "TAL-001",
				"dailyRate": 25.50
			}
			""";

		createEquipment(request)
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("La solicitud contiene datos inválidos"))
			.andExpect(jsonPath("$.errors.name").isNotEmpty());

		assertThat(equipmentRepository.count()).isZero();
	}

	@Test
	@DisplayName("E8: Rechazar un alta con la tarifa en cero responde 400")
	void creatingEquipmentWithZeroDailyRateReturns400() throws Exception {
		String request = """
			{
				"name": "Taladro",
				"serial": "TAL-001",
				"dailyRate": 0
			}
			""";

		createEquipment(request)
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("La solicitud contiene datos inválidos"))
			.andExpect(jsonPath("$.errors.dailyRate").isNotEmpty());

		assertThat(equipmentRepository.count()).isZero();
	}

	@Test
	@DisplayName("E3: Listar todos los equipos responde 200 ordenados por id")
	void listingEquipmentReturns200OrderedById() throws Exception {
		createEquipment(EQUIPMENT_REQUEST)
			.andExpect(status().isCreated());

		String secondRequest = """
			{
				"name": "Rotomartillo",
				"serial": "ROT-001",
				"dailyRate": 30.00
			}
			""";
		createEquipment(secondRequest)
			.andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/equipment")
			.with(adminToken()))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.length()").value(2))
			.andExpect(jsonPath("$[0].id").value(1))
			.andExpect(jsonPath("$[0].name").value("Taladro"))
			.andExpect(jsonPath("$[0].serial").value("TAL-001"))
			.andExpect(jsonPath("$[0].dailyRate").value(25.50))
			.andExpect(jsonPath("$[0].status").value("AVAILABLE"))
			.andExpect(jsonPath("$[1].id").value(2))
			.andExpect(jsonPath("$[1].name").value("Rotomartillo"))
			.andExpect(jsonPath("$[1].serial").value("ROT-001"))
			.andExpect(jsonPath("$[1].dailyRate").value(30.00))
			.andExpect(jsonPath("$[1].status").value("AVAILABLE"));
	}

	@Test
	@DisplayName("E4: Listar el catálogo sin equipos responde 200 con una lista vacía")
	void listingEmptyCatalogReturns200WithEmptyList() throws Exception {
		mockMvc.perform(get("/api/v1/equipment")
			.with(adminToken()))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$").isArray())
			.andExpect(jsonPath("$").isEmpty());
	}

	@Test
	@DisplayName("E5: Consultar un equipo existente responde 200")
	void findingExistingEquipmentReturns200() throws Exception {
		createEquipment(EQUIPMENT_REQUEST)
			.andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/equipment/{id}", 1)
			.with(adminToken()))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.id").value(1))
			.andExpect(jsonPath("$.name").value("Taladro"))
			.andExpect(jsonPath("$.serial").value("TAL-001"))
			.andExpect(jsonPath("$.dailyRate").value(25.50))
			.andExpect(jsonPath("$.status").value("AVAILABLE"));
	}

	@Test
	@DisplayName("E6: Consultar un equipo inexistente responde 404")
	void findingMissingEquipmentReturns404() throws Exception {
		mockMvc.perform(get("/api/v1/equipment/{id}", 99)
			.with(adminToken()))
			.andExpect(status().isNotFound())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(404))
			.andExpect(jsonPath("$.detail").value("No existe el equipo con id 99"));
	}

	private ResultActions createEquipment(String request) throws Exception {
		return mockMvc.perform(post("/api/v1/equipment")
			.with(adminToken())
			.contentType(MediaType.APPLICATION_JSON)
			.content(request));
	}

	private JwtRequestPostProcessor adminToken() {
		return jwt().authorities(new SimpleGrantedAuthority(Roles.ADMIN_AUTHORITY));
	}
}
