package com.bistrobyte.order.contract;

import com.bistrobyte.order.client.ItemValidationRequestDto;
import com.bistrobyte.order.client.ItemValidationResponseDto;
import com.bistrobyte.order.client.MenuItemDto;
import com.bistrobyte.order.client.MenuServiceClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.stubrunner.spring.AutoConfigureStubRunner;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerProperties;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Consumer side of the order-service → menu-service contract.
 *
 * <p>Stub Runner starts a WireMock server generated from the same contract files that menu-service is tested
 * against (../contracts/menu-service, copied onto the test classpath by the POM) and registers it as
 * "menu-service" for service discovery. The real OpenFeign client then calls it through the load balancer, so this
 * proves order-service can read every answer menu-service promises to give. If either side changes the format,
 * one of the two builds fails.</p>
 */
@SpringBootTest
@AutoConfigureStubRunner(
        ids = "com.bistrobyte:menu-service",
        stubsMode = StubRunnerProperties.StubsMode.CLASSPATH,
        generateStubs = true)
class MenuServiceContractTest {

    @Autowired
    private MenuServiceClient menuServiceClient;

    @Test
    void availableBasketComesBackWithNamesPricesAndPrepTimes() {
        ItemValidationResponseDto response =
                menuServiceClient.validateItems(new ItemValidationRequestDto(List.of("m5", "m11")));

        assertThat(response.isAllAvailable()).isTrue();
        assertThat(response.getSoldOutItems()).isEmpty();
        assertThat(response.getNotFoundItems()).isEmpty();
        assertThat(response.getValidatedItems()).containsOnlyKeys("m5", "m11");

        MenuItemDto butterChicken = response.getValidatedItems().get("m5");
        assertThat(butterChicken.getName()).isEqualTo("Murgh Makhani (Butter Chicken)");
        assertThat(butterChicken.getPrice()).isEqualTo(425.0);
        assertThat(butterChicken.getPrepTime()).as("needed for the kitchen ETA").isEqualTo(20);
        assertThat(butterChicken.getAvailabilityStatus()).isTrue();
    }

    @Test
    void soldOutDishIsReportedByName() {
        ItemValidationResponseDto response =
                menuServiceClient.validateItems(new ItemValidationRequestDto(List.of("m3")));

        assertThat(response.isAllAvailable()).isFalse();
        assertThat(response.getSoldOutItems()).containsExactly("Punjabi Samosa Chaat (m3)");
    }

    @Test
    void unknownDishIsReportedAsNotFound() {
        ItemValidationResponseDto response =
                menuServiceClient.validateItems(new ItemValidationRequestDto(List.of("x99")));

        assertThat(response.isAllAvailable()).isFalse();
        assertThat(response.getNotFoundItems()).containsExactly("x99");
        assertThat(response.getSoldOutItems()).isEmpty();
    }
}
