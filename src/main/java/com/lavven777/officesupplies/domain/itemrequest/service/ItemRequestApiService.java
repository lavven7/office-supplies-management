package com.lavven777.officesupplies.domain.itemrequest.service;

import com.lavven777.officesupplies.domain.itemrequest.dto.ItemRequestDtos;
import com.lavven777.officesupplies.domain.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

/** Maps lazy associations to response DTOs inside the transaction, including when OSIV is disabled. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ItemRequestApiService {
    private final ItemRequestService service;

    public List<ItemRequestDtos.Response> list(User user) {
        return service.findAccessibleRequests(user).stream().map(ItemRequestDtos.Response::from).toList();
    }

    public ItemRequestDtos.Response detail(Long id, User user) {
        return ItemRequestDtos.Response.from(service.findAccessibleRequest(id, user));
    }

    @Transactional
    public ItemRequestDtos.Response create(User user, ItemRequestDtos.Create body) {
        return ItemRequestDtos.Response.from(service.createRequest(user.getId(), body.itemId(), body.quantity()));
    }
}
