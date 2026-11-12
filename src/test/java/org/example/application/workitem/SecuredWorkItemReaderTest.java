package org.example.application.workitem;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class SecuredWorkItemReaderTest {
    @Test
    void shouldNotCallDelegateWhenAccessDenied() {
        WorkItemReader delegate = mock(WorkItemReader.class);
        WorkItemAccessService accessService = mock(WorkItemAccessService.class);
        SecuredWorkItemReader reader = new SecuredWorkItemReader(delegate, accessService);
        UUID workItemId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        doThrow(new SecurityException("Access denied"))
                .when(accessService).checkReadAccess(workItemId, userId);

        assertThatThrownBy(() -> reader.getEstimatedHours(workItemId, userId))
                .isInstanceOf(SecurityException.class)
                .hasMessage("Access denied");

        verify(accessService).checkReadAccess(workItemId, userId);
        verifyNoInteractions(delegate);
    }
}
