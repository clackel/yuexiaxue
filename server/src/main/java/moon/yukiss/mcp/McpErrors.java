package moon.yukiss.mcp;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import moon.yukiss.common.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/** MCP 工具不经过控制器，在这里补上参数校验，并把意外错误换成不泄露细节的提示。 */
@Component
public class McpErrors {
    private static final Logger log = LoggerFactory.getLogger(McpErrors.class);

    private final Validator validator;

    public McpErrors(Validator validator) {
        this.validator = validator;
    }

    public <T> T validated(T request) {
        validator.validate(request).stream()
                .map(ConstraintViolation::getMessage)
                .sorted()
                .findFirst()
                .ifPresent(message -> {
                    throw new BusinessException(message);
                });
        return request;
    }

    public <T> T guard(Supplier<T> action) {
        try {
            return action.get();
        } catch (BusinessException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            log.error("MCP tool failed", ex);
            throw new BusinessException("服务暂时不可用，请稍后再试");
        }
    }
}
