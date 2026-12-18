package com.devtalles.rental.rental;

import com.devtalles.rental.TestcontainersConfiguration;
import com.devtalles.rental.rental.repository.RentalRepository;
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

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Sql("/db/clean.sql")
class RentalScenarioTests {

	private static final String EQUIPMENT_REQUEST = """
		{
			"name": "Taladro",
			"serial": "TAL-001",
			"dailyRate": 100
		}
		""";
	private static final String OTHER_EQUIPMENT_REQUEST = """
		{
			"name": "Rotomartillo",
			"serial": "ROT-001",
			"dailyRate": 100
		}
		""";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private RentalRepository rentalRepository;

	@MockitoBean
	private JwtDecoder jwtDecoder;

	@Test
	@DisplayName("E1: Alquilar un equipo del catálogo responde 201")
	void rentingCatalogEquipmentByDayReturns201() throws Exception {
		createEquipment(EQUIPMENT_REQUEST)
			.andExpect(status().isCreated());
		LocalDate startDate = LocalDate.now().plusDays(1);
		LocalDate endDate = startDate.plusDays(2);

		createRental(rentalRequest(1L, startDate, endDate))
			.andExpect(status().isCreated())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.equipmentId").value(1))
			.andExpect(jsonPath("$.startDate").value(startDate.toString()))
			.andExpect(jsonPath("$.endDate").value(endDate.toString()))
			.andExpect(jsonPath("$.pricingMode").value("DAILY"))
			.andExpect(jsonPath("$.amount").value(300));

		assertThat(rentalRepository.count()).isEqualTo(1);
	}

	@Test
	@DisplayName("E2: Cobrar un alquiler por semana responde 201")
	void rentingEquipmentForTenDaysChargesWeeklyRateAndReturns201() throws Exception {
		createEquipment(EQUIPMENT_REQUEST)
			.andExpect(status().isCreated());
		LocalDate startDate = LocalDate.now().plusDays(1);
		LocalDate endDate = startDate.plusDays(9);

		createRental(rentalRequest(1L, startDate, endDate))
			.andExpect(status().isCreated())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.equipmentId").value(1))
			.andExpect(jsonPath("$.startDate").value(startDate.toString()))
			.andExpect(jsonPath("$.endDate").value(endDate.toString()))
			.andExpect(jsonPath("$.pricingMode").value("WEEKLY"))
			.andExpect(jsonPath("$.amount").value(900));

		assertThat(rentalRepository.count()).isEqualTo(1);
	}

	@Test
	@DisplayName("E3: Rechazar un alquiler superpuesto responde 409")
	void rentingEquipmentOnLastDayOfExistingRentalReturns409() throws Exception {
		createEquipment(EQUIPMENT_REQUEST)
			.andExpect(status().isCreated());
		LocalDate startDate = LocalDate.now().plusDays(1);
		LocalDate endDate = startDate.plusDays(2);
		createRental(rentalRequest(1L, startDate, endDate))
			.andExpect(status().isCreated());

		createRental(rentalRequest(1L, endDate, endDate.plusDays(2)))
			.andExpect(status().isConflict())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(409))
			.andExpect(jsonPath("$.detail").value("El equipo con id 1 ya está alquilado en fechas superpuestas"));

		assertThat(rentalRepository.count()).isEqualTo(1);
	}

	@Test
	@DisplayName("E4: Alquilar un equipo en un período no superpuesto responde 201")
	void rentingEquipmentAfterExistingRentalReturns201() throws Exception {
		createEquipment(EQUIPMENT_REQUEST)
			.andExpect(status().isCreated());
		LocalDate startDate = LocalDate.now().plusDays(1);
		LocalDate endDate = startDate.plusDays(2);
		createRental(rentalRequest(1L, startDate, endDate))
			.andExpect(status().isCreated());
		LocalDate nextStartDate = endDate.plusDays(1);
		LocalDate nextEndDate = nextStartDate.plusDays(2);

		createRental(rentalRequest(1L, nextStartDate, nextEndDate))
			.andExpect(status().isCreated())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.equipmentId").value(1))
			.andExpect(jsonPath("$.startDate").value(nextStartDate.toString()))
			.andExpect(jsonPath("$.endDate").value(nextEndDate.toString()))
			.andExpect(jsonPath("$.pricingMode").value("DAILY"))
			.andExpect(jsonPath("$.amount").value(300));

		assertThat(rentalRepository.count()).isEqualTo(2);
	}

	@Test
	@DisplayName("E5: Alquilar otros equipos en las mismas fechas responde 201")
	void rentingOtherEquipmentForSameDatesReturns201() throws Exception {
		createEquipment(EQUIPMENT_REQUEST)
			.andExpect(status().isCreated());
		createEquipment(OTHER_EQUIPMENT_REQUEST)
			.andExpect(status().isCreated());
		LocalDate startDate = LocalDate.now().plusDays(1);
		LocalDate endDate = startDate.plusDays(2);
		createRental(rentalRequest(1L, startDate, endDate))
			.andExpect(status().isCreated());

		createRental(rentalRequest(2L, startDate, endDate))
			.andExpect(status().isCreated())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.equipmentId").value(2))
			.andExpect(jsonPath("$.startDate").value(startDate.toString()))
			.andExpect(jsonPath("$.endDate").value(endDate.toString()))
			.andExpect(jsonPath("$.pricingMode").value("DAILY"))
			.andExpect(jsonPath("$.amount").value(300));

		assertThat(rentalRepository.count()).isEqualTo(2);
	}

	@Test
	@DisplayName("E6: Rechazar el alquiler de un equipo inexistente responde 404")
	void rentingMissingEquipmentReturns404() throws Exception {
		LocalDate startDate = LocalDate.now();
		LocalDate endDate = startDate.plusDays(2);

		createRental(rentalRequest(99L, startDate, endDate))
			.andExpect(status().isNotFound())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.status").value(404))
			.andExpect(jsonPath("$.detail").value("No existe el equipo con id 99"));

		assertThat(rentalRepository.count()).isZero();
	}

	@Test
	@DisplayName("E7: Rechazar un alquiler con la fecha de fin anterior a la de inicio responde 400")
	void rentingWithEndDateBeforeStartDateReturns400() throws Exception {
		createEquipment(EQUIPMENT_REQUEST)
			.andExpect(status().isCreated());
		LocalDate startDate = LocalDate.now().plusDays(2);
		LocalDate endDate = startDate.minusDays(1);

		createRental(rentalRequest(1L, startDate, endDate))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.detail").value("La solicitud contiene datos inválidos"))
			.andExpect(jsonPath("$.errors.endDateValid").isNotEmpty());

		assertThat(rentalRepository.count()).isZero();
	}

	private ResultActions createEquipment(String request) throws Exception {
		return mockMvc.perform(post("/api/v1/equipment")
			.with(adminToken())
			.contentType(MediaType.APPLICATION_JSON)
			.content(request));
	}

	private ResultActions createRental(String request) throws Exception {
		return mockMvc.perform(post("/api/v1/rentals")
			.with(adminToken())
			.contentType(MediaType.APPLICATION_JSON)
			.content(request));
	}

	private JwtRequestPostProcessor adminToken() {
		return jwt().authorities(new SimpleGrantedAuthority(Roles.ADMIN_AUTHORITY));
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
}
