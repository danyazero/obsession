package ua.danyazero.obsession.spring;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ResourceLoader;

import java.io.IOException;

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class ObsessionAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    Pages obsessionPages(ResourceLoader resources) throws IOException {
        return Pages.load(resources.getClassLoader());
    }
}
