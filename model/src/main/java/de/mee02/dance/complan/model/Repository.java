package de.mee02.dance.complan.model;

import java.util.Set;

public interface Repository<T> {
    Set<T> getAll();
}
