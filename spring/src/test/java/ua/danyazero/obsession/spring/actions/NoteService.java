package ua.danyazero.obsession.spring.actions;

import org.springframework.stereotype.Service;

@Service
public class NoteService {

    public int add(String title) {
        return title.length();
    }

    public void reject(String title) {
        throw new TitleTaken(title);
    }

    public void fail() {
        throw new IllegalStateException("No more notes");
    }
}
