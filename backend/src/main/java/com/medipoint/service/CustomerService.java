package com.medipoint.service;

import com.medipoint.dto.CustomerDto;
import com.medipoint.dto.CustomerRequestDto;
import com.medipoint.dto.SaleResponseDto;
import com.medipoint.exception.CustomException;
import com.medipoint.model.Customer;
import com.medipoint.model.Sale;
import com.medipoint.repository.CustomerRepository;
import com.medipoint.repository.SaleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final SaleRepository saleRepository;

    @Autowired(required = false)
    private EmployeeActivityService employeeActivityService;

    public CustomerService(CustomerRepository customerRepository, SaleRepository saleRepository) {
        this.customerRepository = customerRepository;
        this.saleRepository = saleRepository;
    }

    @Transactional(readOnly = true)
    public Page<CustomerDto> getCustomers(String query, String status, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        String trimmedQuery = (query != null && !query.trim().isEmpty()) ? query.trim() : null;
        String trimmedStatus = (status != null && !status.trim().isEmpty()) ? status.trim().toUpperCase() : null;
        Long numericId = parseNumericId(trimmedQuery);

        Map<Long, Object[]> statsMap = buildCustomerStatsMap();

        return customerRepository.searchCustomers(trimmedQuery, numericId, trimmedStatus, pageable)
                .map(c -> {
                    CustomerDto dto = CustomerDto.fromEntity(c);
                    Object[] stats = statsMap.get(c.getId());
                    if (stats != null) {
                        dto.setTotalPurchases(((Number) stats[1]).longValue());
                        dto.setTotalSpending((BigDecimal) stats[2]);
                        dto.setLastPurchaseDate((LocalDateTime) stats[3]);
                    }
                    return dto;
                });
    }

    @Transactional(readOnly = true)
    public List<CustomerDto> quickSearch(String query) {
        String trimmedQuery = (query != null && !query.trim().isEmpty()) ? query.trim() : null;
        Long numericId = parseNumericId(trimmedQuery);
        return customerRepository.quickSearchActive(trimmedQuery, numericId, PageRequest.of(0, 15))
                .stream()
                .map(CustomerDto::fromEntity)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public CustomerDto getCustomerById(Long id, boolean isOwner) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> CustomException.notFound("Customer not found with ID: " + id));

        CustomerDto dto = CustomerDto.fromEntity(customer);
        List<Sale> sales = saleRepository.findByCustomerIdOrderBySaleDateDesc(id);
        dto.setTotalPurchases(sales.size());
        BigDecimal totalSpending = sales.stream()
                .map(s -> s.getTotalAmount() != null ? s.getTotalAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        dto.setTotalSpending(totalSpending);
        dto.setLastPurchaseDate(sales.isEmpty() ? null : sales.get(0).getSaleDate());
        dto.setPurchaseHistory(sales.stream()
                .map(s -> SaleResponseDto.fromEntity(s, isOwner))
                .collect(Collectors.toList()));
        return dto;
    }

    @Transactional
    public CustomerDto createCustomer(CustomerRequestDto request, String username) {
        String cleanName = request.getName().trim();
        String cleanPhone = request.getPhone().trim();

        if (customerRepository.existsByPhone(cleanPhone)) {
            throw CustomException.conflict("A customer with phone number '" + cleanPhone + "' already exists.");
        }

        Customer customer = new Customer(
                cleanName,
                cleanPhone,
                request.getEmail() != null && !request.getEmail().isBlank() ? request.getEmail().trim().toLowerCase() : null,
                request.getAddress() != null && !request.getAddress().isBlank() ? request.getAddress().trim() : null,
                request.getNotes() != null && !request.getNotes().isBlank() ? request.getNotes().trim() : null,
                username
        );
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            customer.setStatus(request.getStatus().trim().toUpperCase());
        }

        Customer saved = customerRepository.save(customer);
        logActivity(username, "CUSTOMER_CREATED", "Created customer " + saved.getName() + " (" + saved.getPhone() + ")", "CUST-" + saved.getId());
        return CustomerDto.fromEntity(saved);
    }

    @Transactional
    public CustomerDto updateCustomer(Long id, CustomerRequestDto request, String username) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> CustomException.notFound("Customer not found with ID: " + id));

        String cleanName = request.getName().trim();
        String cleanPhone = request.getPhone().trim();

        if (customerRepository.existsByPhoneAndIdNot(cleanPhone, id)) {
            throw CustomException.conflict("Another customer already uses phone number '" + cleanPhone + "'.");
        }

        customer.setName(cleanName);
        customer.setPhone(cleanPhone);
        customer.setEmail(request.getEmail() != null && !request.getEmail().isBlank() ? request.getEmail().trim().toLowerCase() : null);
        customer.setAddress(request.getAddress() != null && !request.getAddress().isBlank() ? request.getAddress().trim() : null);
        customer.setNotes(request.getNotes() != null && !request.getNotes().isBlank() ? request.getNotes().trim() : null);
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            customer.setStatus(request.getStatus().trim().toUpperCase());
        }

        Customer updated = customerRepository.save(customer);
        logActivity(username, "CUSTOMER_UPDATED", "Updated customer " + updated.getName(), "CUST-" + updated.getId());
        return getCustomerById(updated.getId(), true);
    }

    @Transactional
    public void deleteCustomer(Long id, String username) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> CustomException.notFound("Customer not found with ID: " + id));

        // Preserve historical sale snapshots while detaching foreign key reference
        List<Sale> linkedSales = saleRepository.findByCustomerIdOrderBySaleDateDesc(id);
        for (Sale sale : linkedSales) {
            sale.setCustomerId(null);
            saleRepository.save(sale);
        }

        String name = customer.getName();
        customerRepository.delete(customer);
        logActivity(username, "CUSTOMER_DELETED", "Deleted customer " + name, "CUST-" + id);
    }

    private Map<Long, Object[]> buildCustomerStatsMap() {
        Map<Long, Object[]> map = new HashMap<>();
        List<Object[]> rows = saleRepository.aggregateStatsByCustomer();
        if (rows != null) {
            for (Object[] row : rows) {
                if (row[0] != null) {
                    map.put(((Number) row[0]).longValue(), row);
                }
            }
        }
        return map;
    }

    private Long parseNumericId(String query) {
        if (query == null) return null;
        String stripped = query.toUpperCase().startsWith("CUST-") ? query.substring(5) : query;
        if (stripped.matches("\\d+")) {
            try {
                return Long.parseLong(stripped);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private void logActivity(String username, String action, String desc, String ref) {
        if (employeeActivityService != null) {
            employeeActivityService.logByUsername(username, action, "CUSTOMERS", desc, ref);
        }
    }
}
