package com.nova.anonymousplanet.security.xss;

import tools.jackson.core.JsonGenerator;
import tools.jackson.core.io.JsonStringEncoder;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.xss
 * fileName : PlainTextSerializer
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 일반 글자 필드용. HTML 특수문자(& < > ")를 바꾸지 않고 그대로 내보낸다.
 *               응답은 기본으로 이 문자들을 HTML 표기로 바꾸는데(HtmlCharacterEscapes), 관리자가 쓴 글이나 주소는 그대로 보여야 하고
 *               수정 화면에서 다시 저장할 때 바뀐 글자가 저장되면 안 된다. 화면이 HTML 이 아닌 글자로만 보여 주는 필드에만 붙인다.
 *               예: @JsonSerialize(using = PlainTextSerializer.class) String title
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public class PlainTextSerializer extends ValueSerializer<String> {

    @Override
    public void serialize(String value, JsonGenerator generator, SerializationContext context) {
        // 따옴표·줄바꿈처럼 JSON 에 필요한 것만 바꿔 직접 쓴다
        StringBuilder json = new StringBuilder("\"");
        JsonStringEncoder.getInstance().quoteAsString(value, json);
        generator.writeRawValue(json.append('"').toString());
    }
}
