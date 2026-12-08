const TAGS = [
  '짝사랑',
  '계약 호위',
  '원수',
  '스승',
  '비밀 연인',
  '남매',
  '배신',
  '숙적',
  '아버지',
  '옛 기사단 동료',
  '정보 거래',
  '아카데미 친구',
]

/** 노란 띠: 관계 이름 알약이 천천히 흐른다. 마우스를 올리거나 움직임 줄이기 설정이면 멈춘다. */
export function Ribbon() {
  return (
    <div className="ribbon" aria-hidden="true">
      <div className="ribbon-track">
        {/* 같은 목록을 두 번 이어 붙여서 끊김 없이 돈다 */}
        {[...TAGS, ...TAGS].map((t, i) => (
          <span key={i} className="ribbon-pill">
            <i />
            {t}
          </span>
        ))}
      </div>
    </div>
  )
}
