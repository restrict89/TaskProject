package org.example.application.workitem;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WorkItemFacadeTest {
    @Test
    void shouldNotReadWhenAccessDenied() {
        var delegate = mock(WorkItemReader.class);
        var accessService = mock(WorkItemAccessService.class);
        var facade = new WorkItemFacade(new SecuredWorkItemReader(delegate, accessService));
        UUID workItemId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        doThrow(new SecurityException("Access denied"))
                .when(accessService).checkReadAccess(workItemId, userId);

        assertThatThrownBy(() -> facade.getTotalEstimatedHours(workItemId, userId))
                .isInstanceOf(SecurityException.class);

        verifyNoInteractions(delegate);
    }

    @Test
    void shouldCheckAccessBeforeReading() {
        var delegate = mock(WorkItemReader.class);
        var accessService = mock(WorkItemAccessService.class);
        var facade = new WorkItemFacade(new SecuredWorkItemReader(delegate, accessService));
        UUID workItemId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(delegate.getEstimatedHours(workItemId, userId)).thenReturn(8);

        assertThat(facade.getTotalEstimatedHours(workItemId, userId)).isEqualTo(8);

        var order = inOrder(accessService, delegate);
        order.verify(accessService).checkReadAccess(workItemId, userId);
        order.verify(delegate).getEstimatedHours(workItemId, userId);
    }
}
