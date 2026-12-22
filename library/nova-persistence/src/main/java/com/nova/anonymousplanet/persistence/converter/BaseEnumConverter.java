package com.nova.anonymousplanet.persistence.converter;

import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.persistence.converter
 * fileName : BaseEnumConverter
 * author : Jinhong Min
 * date : 2025-04-15
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-04-15      Jinhong Min      최초 생성
 * ==============================================
 */
@Converter
public abstract class BaseEnumConverter<E extends Enum<E> & BaseEnum<T>, T> implements AttributeConverter<E, T> {

    private final Class<E> enumClass;

    protected BaseEnumConverter(Class<E> enumClass) {
        this.enumClass = enumClass;
    }

    @Override
    public T convertToDatabaseColumn(E attribute) {
        return attribute != null ? attribute.getCode() : null;
    }

    @Override
    public E convertToEntityAttribute(T dbData) {
        return dbData != null ? EnumUtils.fromCode(enumClass, dbData) : null;
    }
}