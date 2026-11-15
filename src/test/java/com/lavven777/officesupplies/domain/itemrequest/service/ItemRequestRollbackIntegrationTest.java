package com.lavven777.officesupplies.domain.itemrequest.service;

import com.lavven777.officesupplies.domain.inventory.repository.InventoryHistoryRepository;
import com.lavven777.officesupplies.domain.item.entity.Item;
import com.lavven777.officesupplies.domain.item.repository.ItemRepository;
import com.lavven777.officesupplies.domain.itemrequest.entity.ItemRequest;
import com.lavven777.officesupplies.domain.itemrequest.entity.ItemRequestDetail;
import com.lavven777.officesupplies.domain.itemrequest.entity.ItemRequestStatus;
import com.lavven777.officesupplies.domain.itemrequest.repository.ItemRequestRepository;
import com.lavven777.officesupplies.domain.user.entity.User;
import com.lavven777.officesupplies.domain.user.repository.UserRepository;
import com.lavven777.officesupplies.global.exception.InsufficientStockException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.springframework.dao.OptimisticLockingFailureException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:rollback_test;MODE=MySQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ItemRequestRollbackIntegrationTest {

    @Autowired ItemRequestService service;
    @Autowired ItemRequestRepository requests;
    @Autowired ItemRepository items;
    @Autowired UserRepository users;
    @Autowired PlatformTransactionManager transactionManager;
    @MockitoSpyBean InventoryHistoryRepository histories;

    @Test
    void insufficientStockRollsBackApproval() {
        Fixture fixture = createFixture(101);

        assertThatThrownBy(() -> service.approveRequest(fixture.requestId(), fixture.approverId()))
                .isInstanceOf(InsufficientStockException.class);

        assertUnchanged(fixture);
    }

    @Test
    void historyWriteFailureRollsBackApprovalAndStock() {
        Fixture fixture = createFixture(30);
        // Fail after the service has changed both request state and stock.
        doThrow(new IllegalStateException("simulated history write failure"))
                .when(histories).save(any());

        assertThatThrownBy(() -> service.approveRequest(fixture.requestId(), fixture.approverId()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("simulated history write failure");

        assertUnchanged(fixture);
    }

    @Test
    void concurrentRequestsCannotConsumeTheSameStock() throws Exception {
        Fixture fixture = createFixture(70);
        Long secondRequestId = new TransactionTemplate(transactionManager).execute(status -> {
            ItemRequest first = requests.findByIdWithDetails(fixture.requestId()).orElseThrow();
            ItemRequest second = ItemRequest.builder().requester(first.getRequester()).build();
            second.addDetail(ItemRequestDetail.builder()
                    .item(items.findById(fixture.itemId()).orElseThrow()).quantity(70).build());
            return requests.saveAndFlush(second).getId();
        });

        assertOneApprovalWins(fixture, secondRequestId, 30);
    }

    @Test
    void concurrentApprovalOfSameRequestCreatesOnlyOneOutboundHistory() throws Exception {
        Fixture fixture = createFixture(30);
        assertOneApprovalWins(fixture, fixture.requestId(), 70);
    }

    private void assertOneApprovalWins(Fixture fixture, Long secondRequestId, int expectedStock)
            throws Exception {
        CyclicBarrier loaded = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> approveConcurrently(fixture, fixture.requestId(), loaded));
            var second = executor.submit(() -> approveConcurrently(fixture, secondRequestId, loaded));
            var results = java.util.Arrays.asList(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
            assertThat(results.stream().filter(result -> result == null).count()).isEqualTo(1);
            assertThat(results.stream().filter(result -> result != null).toList())
                    .singleElement().isInstanceOf(OptimisticLockingFailureException.class);
        } finally {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            Item item = items.findById(fixture.itemId()).orElseThrow();
            assertThat(item.getCurrentStock()).isEqualTo(expectedStock);
            assertThat(histories.findByItemOrderByCreatedAtDesc(item)).hasSize(1);
            List<ItemRequest> found = requests.findAllById(
                    java.util.stream.Stream.of(fixture.requestId(), secondRequestId).distinct().toList());
            assertThat(found.stream().filter(request -> request.getStatus() == ItemRequestStatus.APPROVED).count())
                    .isEqualTo(1);
            if (!fixture.requestId().equals(secondRequestId)) {
                assertThat(found.stream().filter(request -> request.getStatus() == ItemRequestStatus.REQUESTED).count())
                        .isEqualTo(1);
            }
        });
    }

    private RuntimeException approveConcurrently(Fixture fixture, Long requestId, CyclicBarrier loaded) {
        try {
            new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                // Both transactions hold the same original state before either approval starts.
                requests.findByIdWithDetails(requestId).orElseThrow();
                try {
                    loaded.await(10, TimeUnit.SECONDS);
                } catch (Exception e) {
                    throw new IllegalStateException("Concurrent test could not synchronize", e);
                }
                service.approveRequest(requestId, fixture.approverId());
            });
            return null;
        } catch (RuntimeException e) {
            return e;
        }
    }

    private Fixture createFixture(int quantity) {
        return new TransactionTemplate(transactionManager).execute(status -> {
            String suffix = UUID.randomUUID().toString();
            User requester = users.save(user("r" + suffix));
            User approver = users.save(user("a" + suffix));
            Item item = items.save(Item.builder()
                    .name("Rollback test item").description("Test fixture").category("Office")
                    .unitPrice(BigDecimal.TEN).currentStock(100).minimumStock(10).build());
            ItemRequest request = ItemRequest.builder().requester(requester).build();
            request.addDetail(ItemRequestDetail.builder().item(item).quantity(quantity).build());
            requests.saveAndFlush(request);
            return new Fixture(request.getId(), approver.getId(), item.getId());
        });
    }

    private void assertUnchanged(Fixture fixture) {
        // A fresh transaction observes persisted state after the service transaction ended.
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            ItemRequest request = requests.findById(fixture.requestId()).orElseThrow();
            Item item = items.findById(fixture.itemId()).orElseThrow();
            assertThat(request.getStatus()).isEqualTo(ItemRequestStatus.REQUESTED);
            assertThat(request.getApprover()).isNull();
            assertThat(request.getApprovalDate()).isNull();
            assertThat(item.getCurrentStock()).isEqualTo(100);
            assertThat(histories.findByItemOrderByCreatedAtDesc(item)).isEmpty();
        });
    }

    private User user(String key) {
        return User.builder().employeeNumber(key.substring(0, 15)).name("Test user")
                .email(key + "@test.local").password("encoded-password")
                .department("Test").position("Staff").build();
    }

    private record Fixture(Long requestId, Long approverId, Long itemId) {}
}
