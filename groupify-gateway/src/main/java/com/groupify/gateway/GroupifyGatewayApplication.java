package com.groupify.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import com.groupify.lbconfig.AnalyticsRandomLoadBalancerConfiguration;

@SpringBootApplication
@EnableDiscoveryClient
@LoadBalancerClient(name = "analytics-service", configuration = AnalyticsRandomLoadBalancerConfiguration.class)
public class GroupifyGatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(GroupifyGatewayApplication.class, args);
    }
}
