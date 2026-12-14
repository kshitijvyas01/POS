package com.medipoint.service;

import com.medipoint.dto.CustomerDto;
import com.medipoint.dto.CustomerRequestDto;
import com.medipoint.dto.VendorDto;
import com.medipoint.dto.VendorRequestDto;
import com.medipoint.exception.CustomException;
import com.medipoint.model.*;
import com.medipoint.repository.CustomerRepository;
import com.medipoint.repository.PurchaseRepository;
import com.medipoint.repository.SaleRepository;
import com.medipoint.repository.VendorRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerVendorServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private SaleRepository saleRepository;

    @Mock
    private VendorRepository vendorRepository;

    @Mock
    private PurchaseRepository purchaseRepository;

    @InjectMocks
    private CustomerService customerService;

    @InjectMocks
    private VendorService vendorService;

    @Test
    @DisplayName("Should create customer and reject duplicate phone numbers")
    void testCreateCustomerAndDuplicatePhone() {
        CustomerRequestDto req = new CustomerRequestDto();
        req.setName("Rajesh Kumar");
        req.setPhone("+91 98201 12345");
        req.setEmail("rajesh@example.com");

        when(customerRepository.existsByPhone("+91 98201 12345")).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> {
            Customer c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });

        CustomerDto created = customerService.createCustomer(req, "owner@medipoint.com");
        assertNotNull(created);
        assertEquals(1L, created.getId());
        assertEquals("Rajesh Kumar", created.getName());

        when(customerRepository.existsByPhone("+91 98201 12345")).thenReturn(true);
        assertThrows(CustomException.class, () -> customerService.createCustomer(req, "owner@medipoint.com"));
    }

    @Test
    @DisplayName("Should search customer by ID and aggregate purchase history & total spending")
    void testCustomerDetailsAndSearchById() {
        Customer c = new Customer("Anita Sharma", "+91 98202 23456", "anita@clinic.in", "Mumbai", null, "owner");
        c.setId(7L);

        Sale s1 = new Sale();
        s1.setId(101L);
        s1.setInvoiceNumber("MED-20261214-0001");
        s1.setCustomerId(7L);
        s1.setTotalAmount(new BigDecimal("250.00"));
        s1.setTotalProfit(new BigDecimal("80.00"));
        s1.setSaleDate(LocalDateTime.now());

        Sale s2 = new Sale();
        s2.setId(102L);
        s2.setInvoiceNumber("MED-20261214-0002");
        s2.setCustomerId(7L);
        s2.setTotalAmount(new BigDecimal("150.00"));
        s2.setTotalProfit(new BigDecimal("40.00"));
        s2.setSaleDate(LocalDateTime.now().minusDays(1));

        when(customerRepository.findById(7L)).thenReturn(Optional.of(c));
        when(saleRepository.findByCustomerIdOrderBySaleDateDesc(7L)).thenReturn(List.of(s1, s2));

        CustomerDto detail = customerService.getCustomerById(7L, false);
        assertEquals(2L, detail.getTotalPurchases());
        assertEquals(new BigDecimal("400.00"), detail.getTotalSpending());
        assertEquals(2, detail.getPurchaseHistory().size());
        assertNull(detail.getPurchaseHistory().get(0).getTotalProfit(), "Worker must not see profit in customer history");

        when(customerRepository.searchCustomers(eq("7"), eq(7L), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(c)));
        when(saleRepository.aggregateStatsByCustomer()).thenReturn(List.of());

        Page<CustomerDto> searchPage = customerService.getCustomers("7", null, 0, 15);
        assertEquals(1, searchPage.getTotalElements());
        assertEquals(7L, searchPage.getContent().get(0).getId());
    }

    @Test
    @DisplayName("Should create vendor, retrieve purchase history, and prevent deleting vendor with orders")
    void testVendorLifecycleAndDeleteGuard() {
        VendorRequestDto req = new VendorRequestDto();
        req.setName("Apollo Med Logistics");
        req.setPhone("+91 98101 11223");
        req.setEmail("orders@apollo.in");
        req.setAddress("Bhiwandi, MH");

        when(vendorRepository.existsByPhone("+91 98101 11223")).thenReturn(false);
        when(vendorRepository.save(any(Vendor.class))).thenAnswer(inv -> {
            Vendor v = inv.getArgument(0);
            v.setId(3L);
            return v;
        });

        VendorDto created = vendorService.createVendor(req, "owner@medipoint.com");
        assertEquals(3L, created.getId());
        assertEquals("Apollo Med Logistics", created.getName());

        Vendor entity = new Vendor("Apollo Med Logistics", null, "+91 98101 11223", "orders@apollo.in", "Bhiwandi", null, new BigDecimal("500.00"), null, "owner");
        entity.setId(3L);
        Purchase p = new Purchase();
        p.setId(11L);
        p.setPurchaseNumber("PO-20261214-0001");
        p.setVendor(entity);
        p.setVendorName(entity.getName());
        p.setStatus(PurchaseStatus.RECEIVED);
        p.setTotalAmount(new BigDecimal("1000.00"));
        p.setPaidAmount(new BigDecimal("500.00"));

        when(vendorRepository.findById(3L)).thenReturn(Optional.of(entity));
        when(purchaseRepository.findByVendorIdOrderByOrderDateDesc(3L)).thenReturn(List.of(p));

        VendorDto detail = vendorService.getVendorById(3L);
        assertEquals(1L, detail.getTotalOrders());
        assertEquals(new BigDecimal("1000.00"), detail.getTotalPurchasedAmount());
        assertEquals(new BigDecimal("500.00"), detail.getPendingPayment());

        assertThrows(CustomException.class, () -> vendorService.deleteVendor(3L, "owner@medipoint.com"));
        verify(vendorRepository, never()).delete(any());
    }
}
