package com.edward.finanzas_backend.mapper;

import com.edward.finanzas_backend.dto.response.CategoryResponse;
import com.edward.finanzas_backend.dto.response.CategorySummary;
import com.edward.finanzas_backend.model.Category;
import org.springframework.stereotype.Component;

@Component
public class CategoryMapper {

    public CategoryResponse toResponse(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getType(),
                category.getIcon(),
                category.getColor(),
                category.isDefault(),
                category.getCreatedAt(),
                category.getUpdatedAt()
        );
    }

    public CategorySummary toSummary(Category category) {
        return new CategorySummary(
                category.getId(),
                category.getName(),
                category.getType(),
                category.getIcon(),
                category.getColor(),
                category.isDefault()
        );
    }
}
