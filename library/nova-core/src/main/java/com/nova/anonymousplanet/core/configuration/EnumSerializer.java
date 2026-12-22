package com.nova.anonymousplanet.core.configuration;


import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;
import com.nova.anonymousplanet.core.constant.BaseEnum;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.configuration
 * fileName : EnumSerializer
 * author : Jinhong Min
 * date : 2025-04-04
 * description :
 * Response에서 Enum객체가 아니라 Code값만 반환
 * @JsonSerialize(using = BaseEnumSerializer.class)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-04-04      Jinhong Min      최초 생성
 * ==============================================
 */
public class EnumSerializer extends ValueSerializer<BaseEnum<?>> {

    @Override
    public void serialize(BaseEnum<?> value, JsonGenerator gen, SerializationContext context) {
        gen.writePOJO(value.getCode());
    }
}
