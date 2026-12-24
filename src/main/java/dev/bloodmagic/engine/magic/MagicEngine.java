package dev.bloodmagic.engine.magic;

import java.util.*;

public final class MagicEngine {
    public enum Result { SUCCESS, UNKNOWN_OPERATION, REQUIREMENTS_NOT_MET, INVALID_CONTEXT }
    private final Map<String, MagicOperation> operations = new LinkedHashMap<String, MagicOperation>();

    public void register(MagicOperation operation) {
        if (operation == null || operation.getId() == null || operation.getId().trim().isEmpty())
            throw new IllegalArgumentException("A valid magic operation is required");
        if (operations.containsKey(operation.getId())) throw new IllegalArgumentException("Duplicate operation: " + operation.getId());
        operations.put(operation.getId(), operation);
    }
    public Result execute(String id, MagicContext context) {
        if (context == null) return Result.INVALID_CONTEXT;
        MagicOperation operation = operations.get(id);
        if (operation == null) return Result.UNKNOWN_OPERATION;
        if (!operation.canExecute(context)) return Result.REQUIREMENTS_NOT_MET;
        operation.execute(context);
        return Result.SUCCESS;
    }
    public Collection<String> getOperationIds() {
        return Collections.unmodifiableCollection(operations.keySet());
    }
}
