package com.depositcock.customer;

import java.time.LocalDateTime;

import com.depositcock.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 구매자 (밴드 댓글 작성자). 밴드 user_key 로 알아보고, user_key 가 없으면 이름으로 알아본다 (13-5-3).
 * identityKey = "u:" + user_key 또는 "n:" + 이름 (BandComment.customerKey 와 같음)
 */
@Entity
@Table(name = "customer")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Customer extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String identityKey;

    private String bandUserKey;

    /** 마지막으로 본 밴드 이름 */
    @Column(nullable = false)
    private String nickname;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    Customer(String identityKey, String bandUserKey, String nickname, LocalDateTime now) {
        this.identityKey = identityKey;
        this.bandUserKey = bandUserKey;
        this.nickname = nickname;
        this.createdAt = now;
    }

    public void rename(String nickname) {
        if (nickname != null && !nickname.isBlank() && !nickname.equals(this.nickname)) {
            this.nickname = nickname;
        }
    }

    /** 화면 표시용 (입금자 별칭 목록) */
    public String label() {
        return nickname;
    }
}
