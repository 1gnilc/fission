package {{basePackage}}.service.impl;

import {{basePackage}}.entity.bo.{{resourceName}}Bo;
import com.example.support.InvalidInputException;
import com.example.support.Messages;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class {{resourceName}}ServiceImplTest {
    @Test
    void create{{resourceName}}RejectsMissingInformationBeforeWriting() {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        Messages messages = mock(Messages.class);
        {{resourceName}}ServiceImpl service = spy(new {{resourceName}}ServiceImpl(publisher, messages));

        assertThatThrownBy(() -> service.create{{resourceName}}(null))
                .isInstanceOf(InvalidInputException.class);
        verify(service, never()).save(any({{resourceName}}Bo.class));
        verifyNoInteractions(publisher);
    }
}
