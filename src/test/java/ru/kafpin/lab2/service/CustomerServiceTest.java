package ru.kafpin.lab2.service;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.kafpin.lab2.entity.Customer;
import ru.kafpin.lab2.repository.CustomerRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @InjectMocks
    private CustomerService customerService;

    private Customer customer;

    @BeforeEach
    void setUp() {
        customer = new Customer();
        customer.setName("Иван");
        customer.setLastName("Петров");
        customer.setNationality("Русский");
        customer.setPhoneNumber("+7 900 000-00-01");
    }

    @Test
    @DisplayName("Получение существующего покупателя по ID")
    void getCustomerById_shouldReturnCustomer() {
        // Arrange
        when(customerRepository.findById(10L))
                .thenReturn(Optional.of(customer));

        // Act
        Customer result = customerService.getCustomerById(10L);

        // Assert
        assertNotNull(result);
        assertAll(
                () -> assertEquals("Иван", result.getName()),
                () -> assertEquals("Петров", result.getLastName()),
                () -> assertEquals("+7 900 000-00-01", result.getPhoneNumber())
        );
    }

    @Test
    @DisplayName("Ошибка при поиске отсутствующего покупателя")
    void getCustomerById_shouldThrowWhenCustomerNotFound() {
        when(customerRepository.findById(99L))
                .thenReturn(Optional.empty());

        EntityNotFoundException exception = assertThrows(
                EntityNotFoundException.class,
                () -> customerService.getCustomerById(99L)
        );

        assertTrue(exception.getMessage().contains("99"));
    }

    @Test
    @DisplayName("Получение списка покупателей по национальности")
    void getCustomersByNationality_shouldReturnCustomers() {
        Customer secondCustomer = new Customer();
        secondCustomer.setName("Алексей");
        secondCustomer.setNationality("Русский");

        when(customerRepository.findAllByNationality("Русский"))
                .thenReturn(List.of(customer, secondCustomer));

        List<Customer> result = customerService.getCustomersByNationality("Русский");

        assertEquals(2, result.size());
        assertAll(
                () -> assertEquals("Иван", result.get(0).getName()),
                () -> assertEquals("Алексей", result.get(1).getName())
        );
    }

    @Test
    @DisplayName("Пустой список, если покупателей указанной национальности нет")
    void getCustomersByNationality_shouldReturnEmptyList() {
        when(customerRepository.findAllByNationality("Итальянец"))
                .thenReturn(List.of());

        List<Customer> result = customerService.getCustomersByNationality("Итальянец");

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("Регистрация сохраняет покупателя со свободным номером телефона")
    void registerCustomer_shouldSaveCustomer() {
        when(customerRepository.existsByPhoneNumber("+7 900 000-00-01"))
                .thenReturn(false);

        customerService.registerCustomer(customer);

        verify(customerRepository, times(1)).save(customer);
    }

    @Test
    @DisplayName("Повторная регистрация номера телефона запрещена")
    void registerCustomer_shouldNotSaveDuplicatePhoneNumber() {
        when(customerRepository.existsByPhoneNumber("+7 900 000-00-01"))
                .thenReturn(true);

        assertThrows(
                IllegalArgumentException.class,
                () -> customerService.registerCustomer(customer)
        );

        verify(customerRepository, never()).save(any(Customer.class));
    }

    @Test
    @DisplayName("Удаление существующего покупателя")
    void deleteCustomer_shouldDeleteCustomer() {
        when(customerRepository.findById(10L))
                .thenReturn(Optional.of(customer));

        customerService.deleteCustomer(10L);

        verify(customerRepository, times(1)).deleteById(10L);
    }

    @Test
    @DisplayName("Отсутствующего покупателя удалить нельзя")
    void deleteCustomer_shouldNotDeleteWhenCustomerNotFound() {
        when(customerRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> customerService.deleteCustomer(99L)
        );

        verify(customerRepository, never()).deleteById(anyLong());
    }
}
