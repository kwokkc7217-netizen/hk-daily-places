package com.hkdaily.places.config;

import com.mongodb.client.MongoClients;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * MongoDB Atlas connection: the bean only starts when MONGODB_URI is set.
 * If unset, all of search falls back to Postgres and the site keeps running.
 */
@Configuration
public class MongoConfig {

    @Bean
    @ConditionalOnExpression("'${app.mongo.uri:}' != ''")
    public MongoTemplate mongoTemplate(
            @Value("${app.mongo.uri}") String uri,
            @Value("${app.mongo.database:hkplaces}") String database) {
        return new MongoTemplate(MongoClients.create(uri), database);
    }
}
