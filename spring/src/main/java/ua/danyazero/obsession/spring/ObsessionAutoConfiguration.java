package ua.danyazero.obsession.spring;

import org.springframework.beans.factory.BeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ResourceLoader;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;
import ua.danyazero.obsession.runtime.ActionDispatcher;
import ua.danyazero.obsession.runtime.Dependencies;

import java.io.IOException;
import java.util.Optional;

import static org.springframework.web.servlet.function.RequestPredicates.path;

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(ObsessionProperties.class)
public class ObsessionAutoConfiguration {

    private static final String ASSETS = "/_obsession/";
    private static final String ASSET = ASSETS + "{version:[0-9a-f]{8}}/{*file}";

    @Bean
    @ConditionalOnMissingBean
    Pages obsessionPages(ResourceLoader resources) throws IOException {
        return Pages.load(resources.getClassLoader());
    }

    @Bean
    @ConditionalOnMissingBean
    ActionDispatcher obsessionActions(ResourceLoader resources) throws IOException {
        return ActionDispatcher.load(resources.getClassLoader());
    }

    @Bean
    RouterFunction<ServerResponse> obsessionRoutes(
            Pages pages,
            ActionDispatcher actions,
            ObsessionProperties properties,
            ResourceLoader resources,
            BeanFactory beans
    ) throws IOException {
        if (pages.all().isEmpty()) return request -> Optional.empty();

        var modules = ModuleFiles.load(resources.getClassLoader());
        var assets = ASSETS + modules.version() + "/";
        var codec = new JacksonStateCodec();
        Dependencies dependencies = beans::getBean;
        var routes = RouterFunctions.route();
        for (var page : pages.all()) {
            routes.GET(page.entry().path(), new PageHandler(page.shell(), codec, dependencies, assets, properties.actions().path()));
            routes.route(path(page.entry().path()), PageHandler::notAllowed);
        }
        var endpoint = properties.actions().path() + "/{hash}";
        routes.GET(ASSET, AssetHandler.load(resources.getClassLoader(), pages.all(), modules));
        routes.POST(endpoint, new ActionHandler(codec, actions, dependencies));
        routes.route(path(ASSET), PageHandler::notAllowed);
        routes.route(path(endpoint), ActionHandler::notAllowed);

        return routes.build();
    }
}
