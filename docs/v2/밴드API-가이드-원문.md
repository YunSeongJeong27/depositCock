# 밴드 Open API 개발 가이드 원문 (받은 페이지 전부)

출처: `developers.band.us` → API → 개발 가이드. 사용자가 보낸 페이지를 가이드 메뉴 순서로 합쳤다. 내용은 **고치지 않고 그대로** 둔다 (가이드 오타 포함).
- **텍스트**: 사용자가 페이지를 텍스트로 옮겨 보낸 것 (2026-12-02). 각 페이지 머리의 `-- 용도:` 줄은 AI가 요청할 때 적은 설명을 사용자가 붙인 것이다.
- **사진**: 사용자가 보낸 캡처(`docs/v2/images/`, 2026-11-30)를 AI가 글자로 옮겨 적은 것. 화면 밖으로 잘린 곳은 `(잘림)`으로 표시했다. 예시 값의 긴 문자열(키·URL)은 작은 글씨라 잘못 읽었을 수 있다. 정확한 값은 사진을 본다.

정리·판단은 `docs/v2/design.md` 8장에 있다.

| # | 페이지 | 받은 방식 | design.md |
|---|---|---|---|
| 1 | 로그인 - OAuth 토큰 얻기 | 사진 15 | 8-1 |
| 2 | 사용자 정보 조회 | 텍스트 | 8-7 |
| 3 | 밴드 목록 조회 | 텍스트 | 8-6 |
| 4 | 글 목록 조회 | 사진 17~21 | 8-2 |
| 5 | 글 상세 조회 | 텍스트 | 8-10 |
| 6 | 댓글 목록 조회 | 텍스트 | 8-4 |
| 7 | 댓글 작성 | 사진 22 | 8-3 |
| 8 | 댓글 삭제 | 텍스트 | 8-9 |
| 9 | 쓰기/삭제 권한 조회 | 텍스트 | 8-8 |
| 10 | 오류 처리 | 텍스트 | 8-5 |
| 11 | Open API Examples | 사진 16 | 9장 |

받지 않은 페이지 (v2에서 안 씀): 글 쓰기, 글 삭제, 앨범 목록 조회, 사진 목록 조회

---

## 1. 로그인 - OAuth 토큰 얻기 (사진 15)

```text
[왼쪽 메뉴]
Overview
개발 가이드
  로그인 - OAuth 토큰 얻기
  사용자 정보 조회
  밴드 목록 조회
  글 목록 조회
  글 상세 조회
  글 쓰기
  글 삭제
  댓글 목록 조회
  댓글 작성
  댓글 삭제
  쓰기/삭제 권한 조회
  앨범 목록 조회
  사진 목록 조회
  오류 처리
Open API Examples

[본문]
로그인 - OAuth 토큰 얻기

밴드 오픈 API를 사용하기 위해서는 인증 토큰(access token)이 필요합니다.

(안내 상자) 인증 토큰(access token)
밴드 개발자 센터의 '내 서비스'에서 클라이언트마다 '밴드 계정 연동'을 클릭(잘림)
로그인한 사용자 한 사람의 권한으로만 밴드 오픈 API를 사용할 수 있습니다(잘림)

OAuth 2.0.에 따라 인증 토큰을 얻어오는 과정은 크게 두 단계로 이루어집니다.
  1. 밴드 인증페이지를 통해 code 받기
  2. 받은 code 를 이용하여 서버로부터 토큰 발급받기

먼저 내서비스 에서 이용할 서비스를 선택하세요.

서비스가 보이지 않는다면 하단에서 서비스 등록부터 시작할 수 있습니다.

서비스의 Client ID, Client Secret, Redirect URI를 확인한 다음 authorization cod(잘림)

    https://auth.band.us/oauth2/authorize?response_type=c(잘림)
    urlencoded}

Request
    GET /oauth2/authorize?response_type=code&client_id={c(잘림)
    Host: auth.band.us

밴드에서 제공하는 페이지에서 로그인 과정이 진행됩니다. 인증이 성공적으로 완료되면(잘림)

Response
    HTTP/1.1 302 Found
    Location: {redirect_uri}?code={authorization_code}
    Content-Length: 0
    Content-Type: text/plain; charset=UTF-8

(주의 상자)
  • 내 서비스 등록할때 redirect_uri 항목에는 서비스의 도메인까지만 입력(잘림)
  • 반면, 인증 code 받기(auth.band.us/oauth2/authorize) 요청의 {re(잘림)

발급받은 authorization code를 사용하여 로그인한 사용자의 인증 토큰을 얻을 수 있(잘림)
  1. URL: https://auth.band.us/oauth2/token?grant_type=authorization_co(잘림)
  2. Header: Authorization: Basic {client_id}:{client_secret} 형식으로 조합한 (잘림)
```

## 2. 사용자 정보 조회 (텍스트)

```text
-- ==================================================
-- 4. 사용자 정보 조회 (꼭 필요)
-- 용도: 판매자 본인의 user_key를 얻는다. 판매자가 단 댓글(확인 댓글 포함)을 주문 집계에서 뺄 때 필요.
-- ==================================================

사용자 정보 조회

로그인 사용자의 프로필 정보를 가져온다.

Request
URL
[GET] https://openapi.band.us/v2/profile

Parameters
Name | Type | Mandatory | Description
access_token | string | Y | 사용자 인증 접근 토큰
band_key | string | N | 밴드 식별자
                          입력하지 않을 경우, 기본 프로필로 조회됩니다.

Response
response body (json)
Name | Type | Description
result_code | integer | 결과 코드 (성공:1)
result_data.user_key | string | 사용자 식별자
result_data.profile_image_url | string | 프로필 이미지 url
result_data.name | string | 사용자 이름
result_data.is_app_member | bool | 서비스(앱) 연동 여부
result_data.message_allowed | bool | 메시지 수신 허용 여부

{
    "result_code": 1,
    "result_data": {
        "user_key": "1egy84j58_testkey",
        "profile_image_url": "http://band.phinf.campmobile.net/20130719_224/xxxx/test.jpg",
        "name": "Jordan Lee"
        "is_app_member": true,
        "message_allowed": true
    }
}
```

## 3. 밴드 목록 조회 (텍스트)

```text
-- ==================================================
-- 3. 밴드 목록 조회 (꼭 필요)
-- 용도: 판매자가 설정 화면에서 밴드를 고르게 한다. band_key를 직접 찾지 않아도 된다.
-- ==================================================

밴드 목록 조회

로그인 사용자가 가입한 밴드의 목록을 조회한다.

Request
URL
[GET] https://openapi.band.us/v2.1/bands

Parameters
Name | Type | Mandatory | Description
access_token | string | Y | 사용자 인증 접근 토큰

Response
response body (json)
Name | Type | Description
result_code | integer | 결과 코드 (성공:1)
result_data.bands | list | 밴드 목록
result_data.bands[i].name | string | 밴드 이름
result_data.bands[i].band_key | string | 밴드 식별자
result_data.bands[i].cover | string | 밴드 커버 이미지의 url
result_data.bands[i].member_count | integer | 밴드의 멤버 수

{
    "result_code": 1,
    "result_data": {
        "bands" : [{
            "name" : "Golf Club",
            "band_key" : "AzIEz54gxWeSAB_nwygZ84",
            "cover" : "http://img.band.us/111.jpg",
            "member_count" : 100
        }
        ,{
            "name" : "Baseball team",
            "band_key" : "AzIEz54gxWeSAB_nwygZ95",
            "cover" : "http://img.band.us/222.jpg",
            "member_count" : 32
        }]
    }
}
```

## 4. 글 목록 조회 (사진 17~21)

```text
글 목록 조회

특정 밴드의 글 목록을 조회합니다.글 목록은 최신순으로 정렬되어 제공됩니다.

Request
URL
[GET] https://openapi.band.us/v2/band/posts

Parameters
Name | Type | Mandatory | Description
access_token | string | Y | 사용자 인증 접근 토큰
band_key | string | Y | 밴드 식별자
locale | string | Y | 국가 및 언어 (ex. en_US)

Response
response body (json)
Name | Type | Description
result_code | integer | 결과 코드 (성공:1)
result_data.paging | object | 페이징에 필요한 파라미터 정보
result_data.items | list | 글목록

result_data > paging
Name | Type | Description
previous_params | object | 이전 페이징 호출용 파라미터 정보, 현재 제공되지 않습니다.
next_params | object | 다음 페이징 호출용 파라미터 정보

(안내 상자) next_params
페이징 요청 시에는 response의 paging으로 전달되는 next_params을 파라미터로 전달하면 됩니다. 예를 들어 "next_params" : { "after": "aaa", "limit": "20", "band_key" : "bbb", "access_token": "xxx" }를 받았다면, 다음 페이지를 조회하려면 https://openapi.band.us/v2/band/posts?after=aaa&limit=20&band_key=bbb&access_token=xxx&locale=ko_KR과 같이 호출합니다.
단, 현재 단방향만 지원하여 previous_params는 전달되지 않습니다.

result_data > items[i]
Name | Type | Description
content | string | 글 본문 (html 태그가 포함될 경우 이스케이프 처리되어 있습니다.) ex.소환 태그 : <band:refer user_key="abcde">사용자 이름</band:refer>
author | object | 작성자 정보
post_key | string | 글 식별자
comment_count | int | 밴드 식별자
created_at | long | 글 작성일시
photos | list | 사진/동영상 정보로, 동영상은 항상 제일 앞에 노출됩니다.
emotion_count | int | 감정 아이콘수
latest_comments | list | 최근에 글을 남겨진 댓글
band_key | string | 밴드 식별자

result_data > items[i] > author
Name | Type | Description
name | string | 작성자의 이름
description | string | 작성자의 설명
role | string | 작성자의 role
profile_image_url | string | 작성자의 프로필이미지URL
user_key | string | 작성자의 사용자 식별자

result_data > items[i] > photos
Name | Type | Description
height | int | 사진의 높이
width | int | 사진의 너비
created_at | long | 생성일시
url | string | 사진 URL
author | object | 사진 작성자 정보로, "post > author"의 포멧과 동일합니다.
photo_album_key | string | 앨범 식별자
photo_key | string | 사진 식별자
comment_count | int | 댓글수
emotion_count | int | 감정 아이콘수
is_video_thumbnail | boolean | 동영상 섬네일 여부

result_data > items[i] > latest_comments
Name | Type | Description
body | string | 댓글 본문
author | object | 댓글 작성자 정보로, "post > author"의 포멧과 동일합니다.
created_at | long | 생성일시

주의
시간 관련 값은 모두 epoch time으로 표시됩니다.

{
    "result_code": 1,
    "result_data": {
        "paging": {
            "previous_params": null,
            "next_params": {
                "after": "AABsFASmeIbSAib8KSzihCBC",
                "limit": "20",
                "band_key": "bandkeyxxxx"
                "access_token": "accsstokenxxxx"
            }
        },
        "items": [{
            "content": "Cotents <band:refer user_no=\"\">Jordan</band:refer>   <band:hashtag>#food</band:hashtag>",
            "post_key": "AABhEEQG08e1Fc227z2fRCwv",
            "created_at": 1444288237000,
            "photos": [{
                "width": 640,
                "height": 480,
                "photo_key": "AAACTLxEYqMx09qji9nzAv1V",
                "photo_album_key": null,
                "author": {
                    "name": "Sujan",
                    "description": "This is desc.",
                    "profile_image_url": "http://band.phinf.campmobile.net/20130719_224/yyyyyy/yyyyy.jpg"
                },
                "url": "http://beta.coresos.phinf.naver.net/a/2g8728_c/28aUd015g6pesvlf89uq_ggxdbs.jpg",
                "comment_count": 1,
                "emotion_count": 1,
                "created_at": 1444295780000,
                "is_video_thumbnail": true
            }, {
                "width": 1280,
                "height": 720,
                "photo_key": "AADtBkdo52blVIcH-4y_AotK",
                "photo_album_key": null,
                "author": {
                    "name": "Eddy",
                    "description": "This contents is so...",
                    "profile_image_url": "http://band.phinf.campmobile.net/20130719_224/xxxxxx/xxxxxx.jpg"
                },
                "url": "http://beta.coresos.phinf.naver.net/a/2g8701_9/ac2Ud01515ftew9215e27_ggxdbs.jpg",
                "comment_count": 1,
                "emotion_count": 1,
                "created_at": 1444288237000,
                "is_video_thumbnail": false
            }],
            "comment_count": 7,
            "author": {
                "name": "Charley Lee",
                "description": "This is a description",
                "profile_image_url": "http://band.phinf.campmobile.net/20130719_224/zzzzzz/zzzzz.jpg"
            }
        }...]
    }
}
```

## 5. 글 상세 조회 (텍스트)

```text
-- ==================================================
-- 7. 글 상세 조회 (있으면 좋음)
-- 용도: 공구 등록 때 글 본문 전체를 보여 준다.
-- ==================================================

글 상세 조회

특정 글의 상세정보를 조회합니다.

Request
URL
[GET] https://openapi.band.us/v2.1/band/post

Parameters
Name | Type | Mandatory | Description
access_token | string | Y | 사용자 인증 접근 토큰
band_key | string | Y | 밴드 식별자
post_key | string | Y | 글 식별자

Response
response body (json)
Name | Type | Description
result_code | integer | 결과 코드 (성공:1)
result_data.post | object | 글 상세정보

result_data > post
Name | Type | Description
content | string | 글 본문 (html 태그가 포함될 경우 이스케이프 처리되어 있습니다.) ex.소환 태그 : <band:refer user_key="abcde">사용자 이름</band:refer>
author | object | 작성자 정보
post_key | string | 글 식별자
comment_count | int | 댓글수
created_at | long | 글 작성일시
photo | object | 사진/동영상 정보로, 동영상은 항상 제일 앞에 노출됩니다.
emotion_count | int | 감정 아이콘수
band_key | string | 밴드 식별자
post_read_count | int | 글 읽은 수

result_data > post > author
Name | Type | Description
name | string | 작성자의 이름
description | string | 작성자의 설명
role | string | 작성자의 role
profile_image_url | string | 작성자의 프로필이미지URL
user_key | string | 작성자의 사용자 식별자

result_data > post > photo
Name | Type | Description
height | int | 사진의 높이
width | int | 사진의 너비
created_at | long | 생성일시
url | string | 사진 URL
author | object | 사진 작성자 정보로, "post > author"의 포멧과 동일합니다.
photo_album_key | string | 앨범 식별자
photo_key | string | 사진 식별자
comment_count | int | 댓글수
emotion_count | int | 감정 아이콘수
is_video_thumbnail | boolean | 동영상 섬네일 여부

주의
시간 관련 값은 모두 epoch time으로 표시됩니다.

{
    "result_code": 1,
    "result_data": {
        "post": {
            "content": "This is Cotents.\n To be continue... <band:attachment type=\"photo\" id=\"3452\" /> <band:attachment type=\"video\" id=\"675\" />",
            "video": {
                "175284037": {
                    "height": 360,
                    "width": 640,
                    "is_video_thumbnail": true,
                    "created_at": 1484303791000,
                    "author": {
                        "name": "미니0",
                        "description": "",
                        "role": "member",
                        "profile_image_url": "http://coresos.phinf.naver.net/a/xxxx/xxxxx.png",
                        "user_key": "AACv2efNJhMjHOgGWhfhXg25"
                    },
                    "url": "http://coresos.phinf.naver.net/a/yyyy/yyyy.jpg",
                    "emotion_count": 0,
                    "comment_count": 0,
                    "photo_album_key": null,
                    "photo_key": "AAD7LTDVWfB5GE80Usi_0Y_H"
                }
            },
            "is_multilingual": false,
            "created_at": 1484303791000,
            "author": {
                "name": "Jordan",
                "description": "",
                "role": "member",
                "profile_image_url": "http://coresos.phinf.naver.net/a/yyy/xxx.png",
                "user_key": "AACv2efNJhMjHOgGWhfhXg25"
            },
            "emotion_count": 0,
            "comment_count": 0,
            "post_read_count": 0,
            "post_key": "AAAFJEEalAmkhLXGhOrQCy3h",
            "photo": {
                "5110026620": {
                    "height": 1920,
                    "width": 1440,
                    "is_video_thumbnail": false,
                    "created_at": 1484303791000,
                    "author": {
                        "name": "Charley",
                        "description": "",
                        "role": "member",
                        "profile_image_url": "http://coresos.phinf.naver.net/a/2hj6eg_i/yyyyy.png",
                        "user_key": "AACv2efNJhMjHOgGWhfhXg25"
                    },
                    "url": "http://coresos.phinf.naver.net/a/2hjc4i_d/zzzzz.jpg",
                    "emotion_count": 0,
                    "comment_count": 0,
                    "photo_album_key": null,
                    "photo_key": "AACVbWOG62mcbDJjaYOkSO2c"
                }
            },
            "shared_count": 0,
            "band_key": "AAAbBbMeQHBLh3-y8xxogqBg"
        }
    }
}
```

## 6. 댓글 목록 조회 (텍스트)

```text
-- ==================================================
-- 1. 댓글 목록 조회 (꼭 필요)
-- 용도: 주문 집계의 핵심. 공구 글에 달린 댓글을 읽는다.
-- ==================================================

댓글 목록 조회

특정 글에 달린 댓글 목록을 조회합니다.

[GET] https://openapi.band.us/v2/band/post/comments

Parameters
Name | Type | Mandatory | Description
access_token | string | Y | 사용자 인증 접근 토큰
band_key | string | Y | 밴드 식별자
post_key | string | Y | 글 식별자
sort | string | N | 정렬 종류를 나타낸다. 기본값은 생성순 정렬입니다.
    • +created_at: 생성순 정렬
    • -created_at: 최신순 정렬

Response
response body (json)
Name | Type | Description
result_code | integer | 결과 코드 (성공:1)
result_data.paging | object | 페이징에 필요한 파라미터 정보
result_data.items | list | 댓글목록

result_data > paging
Name | Type | Description
previous_params | object | 이전 페이징 호출용 파라미터 정보, 현재 제공되지 않습니다.
next_params | object | 다음 페이징 호출용 파라미터 정보

next_params
페이징 요청 시에는 response의 paging으로 전달되는 next_params을 파라미터로 전달하면 됩니다. 예를 들어 "next_params" : { "after": "aaa", "limit": "20", "band_key" : "bbb", "access_token": "xxx" }를 받았다면, 다음 페이지를 조회하려면 https://openapi.band.us/v2/band/posts?after=aaa&limit=20&band_key=bbb&access_token=xxx&locale=ko_KR과 같이 호출합니다.
단, 현재 단방향만 지원하여 previous_params는 전달되지 않습니다.

result_data > items[i]
Name | Type | Description
band_key | string | 글 본문 (html 태그가 포함될 경우 이스케이프 처리되어 있습니다.) ex.소환 태그 : <band:refer user_key="abcde">사용자 이름</band:refer>
author | object | 밴드 식별자
post_key | string | 글 식별자
comment_key | string | 댓글 식별자
content | string | 댓글 본문
emotion_count | integer | 감정 아이콘수
is_audio_included | bool | 음성 댓글인지 여부
created_at | long | 댓글 작성일
author | object | 작성자 정보
photo | object | 사진 정보

result_data > items[i] > author
Name | Type | Description
name | string | 작성자의 이름
description | string | 작성자의 설명
role | string | 작성자의 role
profile_image_url | string | 작성자의 프로필이미지URL
user_key | string | 작성자의 사용자 식별자

result_data > items[i] > photo
Name | Type | Description
url | string | 사진 URL
height | int | 사진의 높이
width | int | 사진의 너비

주의
시간 관련 값은 모두 epoch time으로 표시됩니다.

{
    "result_code": 1,
    "result_data": {
        "paging": {
            "previous_params": null,
            "next_params": {
                "after": "AABsFASmeIbSAib8KSzihCBC",
                "post_key": "pxx",
                "band_key": "bxx",
                "access_token": "xxxx"
            }
        },
        "items": [{
            "content": "This is content... <band:refer user_no=\"122\">Sujan</band:refer>",
            "sticker": null,
            "photo": {
                "url": "http://beta.coresos.phinf.naver.net/a/2g85c8_c/173Ud015tfd2ude1umx7_ggxdbs.jpg",
                "width": 1280,
                "height": 720
            },
            "comment_key": "AADGZXHAFeWdd1NaGsc5hN07",
            "emotion_count": 1,
            "author": {
                "name": "Jordan Lee  ",
                "description": "ㅋㅋ",
                "profile_image_url": "http://band.phinf.campmobile.net/20130719_224/yyyy/xxxxx.jpg"
            },
            "created_at": 1444110980000,
            "is_audio_comment": false
        }, {
            "content": "This is Content...",
            "sticker": null,
            "photo": null,
            "comment_key": "AABsFASmeIbSAib8KSzihCBC",
            "emotion_count": 0,
            "author": {
                "name": "Jordan Lee  ",
                "description": "I'm ... ",
                "profile_image_url": "http://band.phinf.campmobile.net/20130719_224/xxx/yyyyyy.jpg"
            },
            "created_at": 1444199762000,
            "is_audio_comment": false
        }],
        "update_param": {...}
    }
}
```

## 7. 댓글 작성 (사진 22)

```text
댓글 작성

특정 글에 댓글을 작성합니다.

Request
URL
[POST] https://openapi.band.us/v2/band/post/comment/create

Parameters
Name | Type | Mandatory | Description
access_token | string | Y | 사용자 인증 접근 토큰
band_key | string | Y | 밴드 식별자
post_key | string | Y | 글 식별자
body | string | Y | 댓글 본문

Response
response body (json)
Name | Type | Description
result_code | integer | 결과 코드 (성공:1)
result_data.message | string | 결과 메세지

{
        "result_code": 1,
        "result_data": {
                "message" : "success"
        }
}
```

## 8. 댓글 삭제 (텍스트)

```text
-- ==================================================
-- 6. 댓글 삭제 (있으면 좋음)
-- 용도: 확인 댓글을 잘못 보냈을 때 v2에서 바로 지운다.
-- ==================================================

댓글 삭제

특정 댓글을 삭제합니다. 동일한 Client ID에서 작성된 댓글을 삭제할 수 있습니다.

Request
URL
[POST] https://openapi.band.us/v2/band/post/comment/remove

Parameters
Name | Type | Mandatory | Description
access_token | string | Y | 사용자 인증 접근 토큰
band_key | string | Y | 밴드 식별자
post_key | string | Y | 글 식별자
comment_key | string | Y | 댓글 식별자

Response
response body (json)
Name | Type | Description
result_code | integer | 결과 코드 (성공:1)
result_data.message | string | 결과 메세지

{
    "result_code": 1,
    "result_data": {
        "message" : "success"
    }
}
```

## 9. 쓰기/삭제 권한 조회 (텍스트)

```text
-- ==================================================
-- 5. 쓰기/삭제 권한 조회 (있으면 좋음)
-- 용도: 판매자 계정이 그 밴드에 댓글을 달 권한이 있는지 미리 확인해 화면에 알려 준다.
-- ==================================================

쓰기/삭제 권한 조회 API

로그인 사용자가 특정 밴드에 쓰기/삭제 권한을 가지고 있는지 조회합니다.
밴드 리더의 설정에 따라 사용자가 가입해 있는 밴드이지만 글쓰기/댓글쓰기 권한이 없는 경우도 있으니, 이 API 조회 결과를 확인 후에 권한이 있는 경우에만 글쓰기/댓글쓰기를 시도하면 됩니다.

Request
URL
[GET] https://openapi.band.us/v2/band/permissions

Parameters
Name | Type | Mandatory | Description
access_token | string | Y | 사용자 인증 접근 토큰
band_key | string | Y | 밴드 식별자
permissions | list | Y | 조회할 권한목록으로 쉼표(,)로 구분해 전달합니다. (ex, permissions=posting,commenting)
    • posting: 글 작성
    • commenting: 댓글 작성
    • contents_deletion: 글/댓글 삭제 (작성자 검사 안함)

Response
response body (json)
Name | Type | Description
result_code | integer | 결과 코드 (성공:1)
result_data.permissions | list | 필터링된 권한 목록

{
    "result_code": 1,
    "result_data": {
        "permission" : [
            "posting",
            "commenting"
        ]
    }
}
```

## 10. 오류 처리 (텍스트)

```text
-- ==================================================
-- 2. 오류 처리 (꼭 필요)
-- 용도: result_code 목록. 토큰 만료·너무 잦은 호출 때 밴드 서버가 돌려주는 값 확인.
-- ==================================================

오류 처리

실패 시 result_code
result_code | message | description | resolution
211 | Invalid Parameters | |
212 | Insufficient Parameters | | 필수 파라미터를 확인하고 추가해 주세요.
1001 | App quota has been exceeded | 쿼터 초과 |
1002 | User quota has been exceeded | 사용자별 쿼터 초과 |
1003 | Cool down time restriction | 쿨타임 제한(짧은 시간 안에 연속 호출 불가) | 쿨타임 제한이 해제된 후에 다시 시도하세요.
2142 | Only Band Leaders are allowed to do this | 밴드 리더만 허용하는 기능 |
2300 | Invalid response | 서버 응답 오류 | 정의되지 않은 오류입니다. 클라이언트 ID와 요청 URL, 파라미터 정보를 첨부하여 고객센터에 문의해 주세요.
3000 | Invalid request | 잘못된 호출 | 경로 및 파라미터 확인 후 다시 시도하세요.
3001 | Exceeded chareacter limit | 문자열의 길이 제한 초과 | 문자열 길이 조정 후 다시 시도하세요.
3002 | Image file size has been exceeded | 첨부 이미지 파일 크기 제한 초과 | 이미지 파일 크기를 줄여서 다시 시도하세요.
3003 | Number of image files has been exceeded | 첨부 이미지 갯수 제한 초과 | 첨부 이미지 수를 줄여서 다시 시도하세요.
10401 | Unauthorized | 인증 실패(인증 토큰이 없거나 만료된 경우) | 로그인하여 새로 인증 토큰을 받아서 다시 시도하세요.
10403 | Forbidden | 접근 차단(권한이 없는 경우) | 해당 기능 사용 권한을 확인해 주시고, 권한을 추가하려면 고객센터로 문의해 주세요.
60000 | Invalid Parameter | 잘못된 파라미터 | 필수 파라미터 확인, 파라미터 타입 확인 후 다시 시도하세요.
60100 | Invalid member | 존재하지 않는 사용자 |
60101 | Not my friend | 사용자의 친구가 아님 |
60102 | Not Band member | 밴드 멤버가 아님(가입하지 않은 밴드에 접근하는 경우) |
60103 | This user is not connected | 연동하지 않은 사용자 |
60104 | This user has already been connected | 이미 연동한 사용자 |
60105 | You are Band Leader. Band has members. | 멤버가 있는데 리더가 탈퇴 시도하는 경우 |
60106 | This function is granted to the specified member. | 특정 멤버에게만 권한이 부여된 기능 |
60200 | This Band is invalid or not connected. | 없는 밴드이거나 연동되지 않은 밴드 |
60201 | You have already joined Band | 이미 가입한 밴드 |
60202 | Exceeded Band Max. | 가입할 수 있는 최대 밴드 수 초과 |
60203 | 앱과 연동된 밴드가 아님 | |
60204 | This Band did not allow access by the user. | 사용자가 접근 불가 설정된 밴드에 접근하는 경우 |
60300 | Receiving message is blocked | 상대방이 메시지 수신 거부 상태 |
60301 | 메시지 형식이 올바르지 않음 | |
60302 | 메시지 서비스 오류 | |
60400 | Only designated member(s) can write post | 글쓰기 권한 없음 |
60401 | 앱과 연동된 포스트가 아님 | |
60402 | 포스트 수정 불가(image 혹은 subpost가 삭제된 경우) | |
60700 | This invitation is invalid | 초대장이 유효하지 않음 |
60800 | Image URL is invalid or the format is not supported | 유효하지 않은 형식의 이미지 URL |
60801 | Album not exists | 존재하지 않은 앨범 ID |

실패 시 result_data
name | type | nullable | description
message | string | N | 오류 메시지
message | string | Y | 오류 상세
```

## 11. Open API Examples (사진 16)

```text
Open API Examples

Javascript
https://github.com/jiwoo-choi/band-api-example
author: 최지우

Kotlin
https://github.com/hyungseok-park/KotlinBandOpenAPI
author: 박형석

Perl
https://github.com/heetakchoi/bandopenapi
author: 최희탁

Dart
https://github.com/gasigogi/bandopenapi
author: 최성환

Ruby
https://github.com/iyaacs/band_open_api-rb
author: 남창현

C
https://github.com/minkuk-kim/bandopenapi
author: 김민국

Python
https://github.com/voyageth/bandopenapi/tree/main/python
author: 권성주

(사진은 여기까지. 아래에 더 있는지는 캡처에 없음)
```
