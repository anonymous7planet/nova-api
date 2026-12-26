// 앱에서 쓰는 아이콘 글꼴을 시안에 넣는다
const fs = require('fs');
const ICON = require('path').join(__dirname, '../../../../nova-app-client/node_modules/@expo/vector-icons/build/vendor/react-native-vector-icons/');
const GLYPH = JSON.parse(fs.readFileSync(ICON + 'glyphmaps/Ionicons.json'));
const FONT = `@font-face{font-family:Ion;src:url(data:font/ttf;base64,${fs.readFileSync(ICON + 'Fonts/Ionicons.ttf').toString('base64')})}.ic{font-family:Ion;font-style:normal;font-weight:400;font-size:20px;line-height:1;color:#6d5bd0}`;
const ic = (name, style = '') => { if (!GLYPH[name]) throw new Error('없는 아이콘 ' + name); return `<i class=ic style="${style}">&#${GLYPH[name]};</i>`; };
module.exports = { FONT, GLYPH, ic };
