package com.stockpilot.service;

import com.stockpilot.exception.InvalidInputException;
import com.stockpilot.model.Customer;
import com.stockpilot.repository.CustomerRepository;
import com.stockpilot.util.Validator;
import java.util.List;
import java.util.Optional;

/**
 * Service class managing Customer operations.
 */
public class CustomerService {
    private final CustomerRepository customerRepository;

    /**
     * Constructs a CustomerService.
     *
     * @param customerRepository the customer database repository
     */
    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    /**
     * Registers a new customer after validating email and phone numbers.
     *
     * @param customer the Customer details
     * @return the saved Customer entity
     * @throws InvalidInputException if validations fail or email already exists
     */
    public Customer addCustomer(Customer customer) {
        if (customer == null) {
            throw new InvalidInputException("Customer cannot be null");
        }
        Validator.validateEmail(customer.getEmail());
        Validator.validatePhone(customer.getPhone());

        // Check if email already registered
        Optional<Customer> existing = customerRepository.findByEmail(customer.getEmail());
        if (existing.isPresent()) {
            throw new InvalidInputException("Customer email '" + customer.getEmail() + "' is already registered");
        }

        return customerRepository.save(customer);
    }

    /**
     * Retrieves all registered customers.
     *
     * @return list of customers
     */
    public List<Customer> getAllCustomers() {
        return customerRepository.findAll();
    }

    /**
     * Finds a customer by ID.
     *
     * @param id customer database ID
     * @return Customer entity
     * @throws InvalidInputException if customer not found
     */
    public Customer findById(Long id) {
        if (id == null) {
            throw new InvalidInputException("Customer ID cannot be null");
        }
        return customerRepository.findById(id)
                .orElseThrow(() -> new InvalidInputException("Customer not found for ID: " + id));
    }

    /**
     * Finds a customer by email.
     *
     * @param email customer email address
     * @return Customer entity
     * @throws InvalidInputException if customer not found
     */
    public Customer findByEmail(String email) {
        Validator.validateEmail(email);
        return customerRepository.findByEmail(email)
                .orElseThrow(() -> new InvalidInputException("Customer not found for email: " + email));
    }
}
