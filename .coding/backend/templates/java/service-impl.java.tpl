package {{basePackage}}.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import {{basePackage}}.dao.{{resourceName}}Dao;
import {{basePackage}}.entity.bo.{{resourceName}}Bo;
import {{basePackage}}.entity.dto.Create{{resourceName}}Dto;
import {{basePackage}}.entity.dto.Update{{resourceName}}Dto;
import {{basePackage}}.event.{{resourceName}}ChangedEvent;
import {{basePackage}}.service.{{resourceName}}Service;
import com.example.support.Guard;
import com.example.support.Messages;
import com.example.support.StringPropertyNormalizer;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class {{resourceName}}ServiceImpl
        extends ServiceImpl<{{resourceName}}Dao, {{resourceName}}Bo>
        implements {{resourceName}}Service {
    private static final int MAX_CODE_LENGTH = 100;
    private static final int MAX_NAME_LENGTH = 255;

    private final ApplicationEventPublisher eventPublisher;
    private final Messages messages;

    public {{resourceName}}ServiceImpl(
            ApplicationEventPublisher eventPublisher,
            Messages messages) {
        this.eventPublisher = eventPublisher;
        this.messages = messages;
    }

    @Transactional
    @Override
    public Long create{{resourceName}}(Create{{resourceName}}Dto dto) {
        Guard.input(dto != null, messages.get("{{messagePrefix}}.information.required"));
        normalize(dto);
        validateCreate(dto);
        Guard.state(findByCode(dto.getCode()).isEmpty(), messages.get("{{messagePrefix}}.code.exists"));

        {{resourceName}}Bo {{resourceVariable}} = toNewBo(dto);
        save({{resourceVariable}});
        eventPublisher.publishEvent({{resourceName}}ChangedEvent.created({{resourceVariable}}.getId()));
        return {{resourceVariable}}.getId();
    }

    @Transactional
    @Override
    public void update{{resourceName}}(Update{{resourceName}}Dto dto) {
        Guard.input(dto != null, messages.get("{{messagePrefix}}.information.required"));
        Guard.input(dto.get{{resourceName}}Id() != null, messages.get("{{messagePrefix}}.selection.required"));
        normalize(dto);

        {{resourceName}}Bo {{resourceVariable}} = getById(dto.get{{resourceName}}Id());
        Guard.found({{resourceVariable}} != null, messages.get("{{messagePrefix}}.update.notFound"));
        applyCompleteUpdate({{resourceVariable}}, dto);
        validateCandidate({{resourceVariable}});
        Optional<{{resourceName}}Bo> duplicate = findByCode({{resourceVariable}}.getCode());
        Guard.state(duplicate.isEmpty() || duplicate.get().getId().equals({{resourceVariable}}.getId()),
                messages.get("{{messagePrefix}}.code.exists"));
        updateById({{resourceVariable}});
        eventPublisher.publishEvent({{resourceName}}ChangedEvent.updated({{resourceVariable}}.getId()));
    }

    @Transactional
    @Override
    public void remove{{resourceName}}(Long {{resourceVariable}}Id) {
        Guard.input({{resourceVariable}}Id != null, messages.get("{{messagePrefix}}.selection.required"));
        {{resourceName}}Bo {{resourceVariable}} = getById({{resourceVariable}}Id);
        Guard.found({{resourceVariable}} != null, messages.get("{{messagePrefix}}.remove.notFound"));
        {{resourceVariable}}.setCode({{resourceVariable}}.getCode()
                + "_deleted_" + {{resourceVariable}}.getId());
        updateById({{resourceVariable}});
        removeById({{resourceVariable}}Id);
        eventPublisher.publishEvent({{resourceName}}ChangedEvent.removed({{resourceVariable}}Id));
    }

    private Optional<{{resourceName}}Bo> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(lambdaQuery().eq({{resourceName}}Bo::getCode, code).one());
    }

    private void normalize(Object dto) {
        StringPropertyNormalizer.trimToNull(dto);
    }

    private void validateCreate(Create{{resourceName}}Dto dto) {
        validateFields(dto.getCode(), dto.getName());
    }

    private void validateCandidate({{resourceName}}Bo {{resourceVariable}}) {
        validateFields({{resourceVariable}}.getCode(), {{resourceVariable}}.getName());
    }

    private void validateFields(String code, String name) {
        Guard.input(code != null, messages.get("{{messagePrefix}}.code.required"));
        Guard.input(name != null, messages.get("{{messagePrefix}}.name.required"));
        Guard.input(code.codePointCount(0, code.length()) <= MAX_CODE_LENGTH,
                messages.get("{{messagePrefix}}.code.tooLong", MAX_CODE_LENGTH));
        Guard.input(name.codePointCount(0, name.length()) <= MAX_NAME_LENGTH,
                messages.get("{{messagePrefix}}.name.tooLong", MAX_NAME_LENGTH));
    }

    private {{resourceName}}Bo toNewBo(Create{{resourceName}}Dto dto) {
        {{resourceName}}Bo {{resourceVariable}} = new {{resourceName}}Bo();
        {{resourceVariable}}.setCode(dto.getCode());
        {{resourceVariable}}.setName(dto.getName());
        return {{resourceVariable}};
    }

    private void applyCompleteUpdate(
            {{resourceName}}Bo {{resourceVariable}},
            Update{{resourceName}}Dto dto) {
        {{resourceVariable}}.setCode(dto.getCode());
        {{resourceVariable}}.setName(dto.getName());
    }
}
