package com.john3.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/** Handler 执行结果 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteResult implements Serializable {

    private boolean success;
    private String message;
    private String output;
    private String errorCode;

    public static ExecuteResult ok(String output) {
        return new ExecuteResult(true, "success", output, null);
    }

    public static ExecuteResult ok() {
        return ok(null);
    }

    public static ExecuteResult fail(String message) {
        return new ExecuteResult(false, message, null, "EXEC_FAILED");
    }

    public static ExecuteResult fail(String code, String message) {
        return new ExecuteResult(false, message, null, code);
    }
}
