package com.qualiapproche.contexte.config;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Response;
import feign.codec.DecodeException;
import feign.codec.Decoder;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Collection;

@Slf4j
public class ApiResponseFeignDecoder implements Decoder {

    private final ObjectMapper objectMapper;

    public ApiResponseFeignDecoder(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Object decode(Response response, Type type) throws IOException {
        if (response.body() == null) {
            return null;
        }
        try (InputStream inputStream = response.body().asInputStream()) {
            JsonNode root = objectMapper.readTree(inputStream);
            if (root != null && root.has("data") && !root.get("data").isNull()) {
                JsonNode dataNode = root.get("data");
                if (!isCollectionOrPage(type) && dataNode.has("content") && dataNode.get("content").isArray()) {
                    JsonNode contentNode = dataNode.get("content");
                    if (contentNode.size() > 0) {
                        dataNode = contentNode.get(0);
                    } else {
                        return null;
                    }
                }
                JavaType javaType = objectMapper.getTypeFactory().constructType(type);
                return objectMapper.convertValue(dataNode, javaType);
            }
            if (root != null) {
                JavaType javaType = objectMapper.getTypeFactory().constructType(type);
                return objectMapper.convertValue(root, javaType);
            }
            return null;
        } catch (Exception e) {
            throw new DecodeException(response.status(), e.getMessage(), response.request(), e);
        }
    }

    private boolean isCollectionOrPage(Type type) {
        if (type instanceof Class<?> clazz) {
            return Collection.class.isAssignableFrom(clazz) || clazz.isArray()
                    || clazz.getName().contains("Page") || clazz.getName().contains("Slice");
        }
        if (type instanceof ParameterizedType pt) {
            return isCollectionOrPage(pt.getRawType());
        }
        return false;
    }
}
