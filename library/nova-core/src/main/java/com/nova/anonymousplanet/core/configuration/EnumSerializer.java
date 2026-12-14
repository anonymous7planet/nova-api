package com.nova.anonymousplanet.core.configuration;


import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import com.nova.anonymousplanet.core.constant.BaseEnum;



/**
 * Response에서 Enum객체가 아니라 Code값만 반환
 * @JsonSerialize(using = BaseEnumSerializer.class)
 */
public class EnumSerializer extends ValueSerializer<BaseEnum<?>> {

    @Override
    public void serialize(BaseEnum<?> value, JsonGenerator gen, SerializationContext context) {
        gen.writePOJO(value.getCode());
    }
}
