package ua.danyazero.obsession.spring;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ResourceLoader;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;

import java.io.IOException;
import java.util.Optional;

import static org.springframework.web.servlet.function.RequestPredicates.path;

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class ObsessionAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    Pages obsessionPages(ResourceLoader resources) throws IOException {
        return Pages.load(resources.getClassLoader());
    }

    @Bean
    RouterFunction<ServerResponse> obsessionRoutes(
            Pages pages,
            ResourceLoader resources
    ) throws IOException {
        if (pages.all().isEmpty()) return request -> Optional.empty();

        var codec = new JacksonStateCodec();
        var routes = RouterFunctions.route();
        for (var page : pages.all()) {
            routes.GET(page.entry().path(), new PageHandler(page.shell(), codec));
            routes.route(path(page.entry().path()), PageHandler::notAllowed);
        }
        routes.GET(PageHandler.ASSETS + "{file}", AssetHandler.load(resources.getClassLoader(), pages.all()));
        routes.route(path(PageHandler.ASSETS + "{file}"), PageHandler::notAllowed);

        return routes.build();
    }
}
