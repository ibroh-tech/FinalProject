package com.example.sampleapi.manual;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

import java.math.BigDecimal;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import com.example.sampleapi.order.OrderRepository;
import com.example.sampleapi.product.Product;
import com.example.sampleapi.product.ProductRepository;
import com.example.sampleapi.user.User;
import com.example.sampleapi.user.UserRepository;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;

/**
 * Manual baseline boundary cases. Together with the Week 2/3 test classes this forms the
 * 30-test manual suite used for the JaCoCo baseline.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ManualBoundaryTest {

    @LocalServerPort
    private int port;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
        cleanDatabase();
    }

    @AfterEach
    void cleanUp() {
        cleanDatabase();
    }

    @Test
    void userAgeLowerBoundaryIsAccepted() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {"name":"Age One","email":"age.one@example.com","age":1}
                        """)
        .when()
                .post("/api/users")
        .then()
                .statusCode(201)
                .body("age", equalTo(1));
    }

    @Test
    void userAgeUpperBoundaryIsAccepted() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {"name":"Age One Twenty","email":"age.120@example.com","age":120}
                        """)
        .when()
                .post("/api/users")
        .then()
                .statusCode(201)
                .body("age", equalTo(120));
    }

    @Test
    void productZeroPriceAndStockAreAccepted() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {"name":"Free Sample","description":"Boundary product","price":0.00,"stock":0}
                        """)
        .when()
                .post("/api/products")
        .then()
                .statusCode(201)
                .body("price", equalTo(0.0f))
                .body("stock", equalTo(0));
    }

    @Test
    void orderQuantityLowerBoundaryIsAccepted() {
        User user = seedUser("boundary.one@example.com");
        Product product = seedProduct("Boundary One", "10.00", 10);

        given()
                .contentType(ContentType.JSON)
                .body(orderJson(user.getId(), product.getId(), 1))
        .when()
                .post("/api/orders")
        .then()
                .statusCode(201)
                .body("quantity", equalTo(1))
                .body("totalPrice", equalTo(10.0f));
    }

    @Test
    void orderQuantityUpperBoundaryIsAccepted() {
        User user = seedUser("boundary.thousand@example.com");
        Product product = seedProduct("Boundary Thousand", "10.00", 1000);

        given()
                .contentType(ContentType.JSON)
                .body(orderJson(user.getId(), product.getId(), 1000))
        .when()
                .post("/api/orders")
        .then()
                .statusCode(201)
                .body("quantity", equalTo(1000))
                .body("totalPrice", equalTo(10000.0f));
    }

    @Test
    void orderQuantityAboveUpperBoundaryIsRejected() {
        User user = seedUser("boundary.over@example.com");
        Product product = seedProduct("Boundary Over", "10.00", 1000);

        given()
                .contentType(ContentType.JSON)
                .body(orderJson(user.getId(), product.getId(), 1001))
        .when()
                .post("/api/orders")
        .then()
                .statusCode(400)
                .body("message", equalTo("Validation failed"))
                .body("details", hasItem("quantity: quantity must be at most 1000"));
    }

    private User seedUser(String email) {
        return userRepository.save(new User("Boundary User", email, 30));
    }

    private Product seedProduct(String name, String price, int stock) {
        return productRepository.save(new Product(name, "Boundary product", new BigDecimal(price), stock));
    }

    private static String orderJson(Long userId, Long productId, int quantity) {
        return """
                {"userId":%d,"productId":%d,"quantity":%d}
                """.formatted(userId, productId, quantity);
    }

    private void cleanDatabase() {
        orderRepository.deleteAll();
        userRepository.deleteAll();
        productRepository.deleteAll();
    }
}
