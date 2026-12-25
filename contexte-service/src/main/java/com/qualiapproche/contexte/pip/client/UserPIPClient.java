package com.qualiapproche.contexte.pip.client;

import com.qualiapproche.contexte.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

@FeignClient(name = "user-service", contextId = "userPIPClient", configuration = FeignConfig.class)
public interface UserPIPClient {

    @GetMapping("/api/v1/user-by-id")
    Map<String, Object> getUserById(@RequestParam("userId") String userId);
}
