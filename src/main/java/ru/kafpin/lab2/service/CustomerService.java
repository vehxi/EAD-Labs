package ru.kafpin.lab2.service;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.kafpin.lab2.entity.Customer;
import ru.kafpin.lab2.repository.CustomerRepository;

import java.util.List;

@Service
@Transactional
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional(readOnly = true)
    public Customer getCustomerById(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Customer not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<Customer> getCustomersByNationality(String nationality) {
        return customerRepository.findAllByNationality(nationality);
    }

    public void registerCustomer(Customer customer) {
        checkPhoneNumberAvailable(customer.getPhoneNumber());
        customerRepository.save(customer);
    }

    public void deleteCustomer(Long id) {
        getCustomerById(id);
        customerRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<Customer> getAllCustomers() {
        return customerRepository.findAll();
    }

    public void updateCustomer(Customer customer) {
        Customer existing = getCustomerById(customer.getId());
        if (!existing.getPhoneNumber().equals(customer.getPhoneNumber())) {
            checkPhoneNumberAvailable(customer.getPhoneNumber());
        }
        customerRepository.save(customer);
    }

    private void checkPhoneNumberAvailable(String phoneNumber) {
        if (customerRepository.existsByPhoneNumber(phoneNumber)) {
            throw new IllegalArgumentException(
                    "Покупатель с таким номером телефона уже зарегистрирован");
        }
    }
}
