package org.examplexxx.trainlog.utils;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Iterator;
import java.util.Map;

/**
 * 解析大模型返回 JSON 的容错工具。
 *
 * <p>模型输出不稳定：可能包 Markdown、字段名用同义词、数字带单位（"250 kcal"）。
 * 这里统一做：提取 JSON、字段名容错（忽略大小写/同义词）、数字兼容字符串。
 */
public final class AiJsonUtil {

    private AiJsonUtil() {
    }

    /**
     * 从模型返回文本中提取 JSON 对象：去掉 ```json 代码块和前后说明文字。
     */
    public static String extractJson(String text) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        String s = text.trim();

        // 去掉 Markdown 代码块：```json ... ``` 或 ``` ... ```
        int codeStart = s.indexOf("```");
        if (codeStart >= 0) {
            int firstLineEnd = s.indexOf('\n', codeStart);
            int codeEnd = s.lastIndexOf("```");
            if (firstLineEnd > 0 && codeEnd > firstLineEnd) {
                s = s.substring(firstLineEnd + 1, codeEnd).trim();
            }
        }

        int start = s.indexOf('{');
        int end = s.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        return s.substring(start, end + 1);
    }

    /**
     * 读整数：字段名容错（calories / calorie / kcal），数字或字符串都支持（"250 kcal" → 250）。
     */
    public static Integer readInt(JsonNode node, String... names) {
        JsonNode value = find(node, names);
        if (value == null || value.isNull()) {
            return null;
        }
        if (value.isNumber()) {
            return value.asInt();
        }
        if (value.isTextual()) {
            String digits = value.asText().replaceAll("[^0-9.-]", "");
            try {
                return (int) Math.round(Double.parseDouble(digits));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    /**
     * 读小数：数字或字符串都支持（"35.5 g" → 35.5）。
     */
    public static BigDecimal readDecimal(JsonNode node, String... names) {
        JsonNode value = find(node, names);
        if (value == null || value.isNull()) {
            return null;
        }
        if (value.isNumber()) {
            return value.decimalValue();
        }
        if (value.isTextual()) {
            String digits = value.asText().replaceAll("[^0-9.-]", "");
            try {
                return new BigDecimal(digits);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    /**
     * 读字符串：字段名容错。
     */
    public static String readText(JsonNode node, String... names) {
        JsonNode value = find(node, names);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return StringUtils.hasText(text) ? text.trim() : null;
    }

    /**
     * 按字段名顺序查找；找不到时忽略大小写再找一轮。
     */
    private static JsonNode find(JsonNode node, String... names) {
        if (node == null || names == null || names.length == 0) {
            return null;
        }
        for (String name : names) {
            JsonNode value = node.get(name);
            if (value != null && !value.isNull()) {
                return value;
            }
        }
        // 忽略大小写兜底
        Iterator<Map.Entry<String, JsonNode>> iterator = node.fields();
        while (iterator.hasNext()) {
            Map.Entry<String, JsonNode> entry = iterator.next();
            for (String name : names) {
                if (entry.getKey().equalsIgnoreCase(name)) {
                    return entry.getValue();
                }
            }
        }
        return null;
    }

    /**
     * 日志截断，避免打印超长内容。
     */
    public static String abbreviate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }
}
