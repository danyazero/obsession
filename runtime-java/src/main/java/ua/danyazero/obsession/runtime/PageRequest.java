package ua.danyazero.obsession.runtime;

import java.util.List;

public interface PageRequest {

    String path(String name);

    List<String> query(String name);
}
