package com.lak.moviebooking.common.config;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Integration tests invoke jobs explicitly; background work must not race their fixtures. */
@Configuration(proxyBeanMethods=false)
@Profile("!test")
@EnableScheduling
class SchedulingConfiguration { }
