package ua.danyazero.obsession.spring;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.regex.Pattern;

@ConfigurationProperties("obsession")
public record ObsessionProperties(@DefaultValue Actions actions) {

    public record Actions(@DefaultValue("/_obsession/actions") String path) {

        private static final Pattern PATH = Pattern.compile("(/[A-Za-z0-9._~-]+)+");

        public Actions {
            if (path == null || !PATH.matcher(path).matches()) {
                throw new IllegalArgumentException("The path of the action endpoint (obsession.actions.path) has one or more segments, "
                                                   + "each with a '/' before it, and no '/' at the end, but is '" + path + "'");
            }
        }
    }
}
