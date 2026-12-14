package ru.kafpin.lab2.controller;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import ru.kafpin.lab2.entity.Customer;
import ru.kafpin.lab2.service.CustomerService;

import java.util.List;

@Controller
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public String customerNotFound() {
        return "redirect:/customers";
    }

    @GetMapping("/customers")
    public String customersPage(
            Model model,
            @RequestParam(name = "nationality", defaultValue = "") String nationality
    ) {
        List<Customer> customers = nationality.isBlank()
                ? customerService.getAllCustomers()
                : customerService.getCustomersByNationality(nationality);

        model.addAttribute("customers", customers);

        return "customers";
    }

    @GetMapping("/customers/details/{id}")
    public String detailsPage(
            Model model,
            @PathVariable("id") Long id
    ) {
        model.addAttribute("selectedCustomer", customerService.getCustomerById(id));

        return "customer_details";
    }

    @GetMapping("/customers/delete/{id}")
    public String deleteCustomerById(
            @PathVariable("id") Long id
    ) {
        customerService.deleteCustomer(id);

        return "redirect:/customers";
    }

    @GetMapping("/customers/add")
    public String addCustomerPage(Model model) {
        model.addAttribute("customer", new Customer());

        return "add_customer";
    }

    @PostMapping("/customers/add")
    public String addCustomer(
            @ModelAttribute Customer customer,
            BindingResult result
    ) {
        if (result.hasErrors()) {
            return "add_customer";
        }

        customer.setId(null);
        try {
            customerService.registerCustomer(customer);
        } catch (IllegalArgumentException exception) {
            result.rejectValue("phoneNumber", "duplicate", exception.getMessage());
            return "add_customer";
        }

        return "redirect:/customers";
    }

    @GetMapping("/customers/update/{id}")
    public String editCustomerPage(
            Model model,
            @PathVariable("id") Long id
    ) {
        model.addAttribute("customer", customerService.getCustomerById(id));

        return "edit_customer";
    }

    @PostMapping("/customers/update")
    public String editCustomer(
            @ModelAttribute Customer customer,
            BindingResult result
    ) {
        if (customer.getId() == null) {
            return "redirect:/customers";
        }
        if (result.hasErrors()) {
            return "edit_customer";
        }

        try {
            customerService.updateCustomer(customer);
        } catch (IllegalArgumentException exception) {
            result.rejectValue("phoneNumber", "duplicate", exception.getMessage());
            return "edit_customer";
        }

        return "redirect:/customers";
    }
}
