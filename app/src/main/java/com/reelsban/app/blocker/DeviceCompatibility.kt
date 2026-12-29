package com.reelsban.app.blocker

enum class OemFamily {
    SAMSUNG,
    XIAOMI,
    OPPO_ONEPLUS_REALME,
    VIVO,
    HUAWEI_HONOR,
    GOOGLE_STOCK,
    OTHER,
}

data class OemPowerGuide(
    val family: OemFamily,
    val title: String,
    val steps: List<String>,
    val preferAppDetailsIntent: Boolean,
)

object DeviceCompatibility {

    fun detectOemFamily(
        manufacturer: String?,
        brand: String? = null,
    ): OemFamily {
        val candidates = listOfNotNull(manufacturer, brand)
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }

        for (value in candidates) {
            when {
                value.contains("samsung") -> return OemFamily.SAMSUNG
                value.contains("xiaomi") || value.contains("redmi") || value.contains("poco") ->
                    return OemFamily.XIAOMI
                value.contains("oppo") ||
                    value.contains("oneplus") ||
                    value.contains("realme") ||
                    value.contains("oplus") -> return OemFamily.OPPO_ONEPLUS_REALME
                value.contains("vivo") || value.contains("iqoo") -> return OemFamily.VIVO
                value.contains("huawei") || value.contains("honor") -> return OemFamily.HUAWEI_HONOR
                value.contains("google") ||
                    value.contains("nothing") ||
                    value.contains("motorola") ||
                    value.contains("sony") -> return OemFamily.GOOGLE_STOCK
            }
        }
        return OemFamily.OTHER
    }

    fun getOemPowerGuide(
        manufacturer: String?,
        brand: String? = null,
    ): OemPowerGuide = when (detectOemFamily(manufacturer, brand)) {
        OemFamily.SAMSUNG -> OemPowerGuide(
            family = OemFamily.SAMSUNG,
            title = "삼성 갤럭시 백그라운드 유지 설정",
            steps = listOf(
                "아래 [설정 열기]를 눌러 [릴스금지] 앱 정보로 이동합니다.",
                "[배터리] 항목을 선택한 뒤 [제한 없음]으로 변경합니다.",
                "디바이스 케어 → 배터리 → 백그라운드 사용 제한에서 절전 상태 앱에 추가되지 않도록 제외해 주세요.",
            ),
            preferAppDetailsIntent = true,
        )
        OemFamily.XIAOMI -> OemPowerGuide(
            family = OemFamily.XIAOMI,
            title = "샤오미 / Redmi / POCO (HyperOS·MIUI) 설정",
            steps = listOf(
                "아래 [설정 열기]를 눌러 앱 정보로 이동한 뒤 [자동 시작]을 허용합니다.",
                "[배터리 절약] 항목에서 [제한 없음]을 선택합니다.",
                "최근 앱 목록에서 [릴스금지] 카드를 길게 눌러 잠금(자물쇠)하면 메모리 정리로 종료되지 않습니다.",
            ),
            preferAppDetailsIntent = true,
        )
        OemFamily.OPPO_ONEPLUS_REALME -> OemPowerGuide(
            family = OemFamily.OPPO_ONEPLUS_REALME,
            title = "OPPO / OnePlus / Realme (ColorOS) 설정",
            steps = listOf(
                "아래 [설정 열기]를 눌러 [릴스금지] 앱 정보로 이동합니다.",
                "[배터리 사용]에서 [백그라운드 활동 허용]을 켭니다.",
                "가능한 경우 [자동 실행 허용]도 켜두면 재부팅·절전 후에도 차단이 유지됩니다.",
            ),
            preferAppDetailsIntent = true,
        )
        OemFamily.VIVO -> OemPowerGuide(
            family = OemFamily.VIVO,
            title = "Vivo / iQOO (FuntouchOS·OriginOS) 설정",
            steps = listOf(
                "아래 [설정 열기]를 눌러 [릴스금지] 앱 정보로 이동합니다.",
                "[배터리]에서 [높은 백그라운드 전력 소비 허용] 또는 [제한 없음]을 선택합니다.",
                "설정 → 권한 관리에서 [자동 시작]을 허용해 주세요.",
            ),
            preferAppDetailsIntent = true,
        )
        OemFamily.HUAWEI_HONOR -> OemPowerGuide(
            family = OemFamily.HUAWEI_HONOR,
            title = "Huawei / Honor 백그라운드 유지 설정",
            steps = listOf(
                "아래 [설정 열기]를 눌러 [릴스금지] 앱 정보로 이동합니다.",
                "[배터리] → [앱 실행]에서 [자동 관리]를 끄고 수동 관리로 전환합니다.",
                "[자동 실행], [보조 실행], [백그라운드에서 실행]을 모두 켜주세요.",
            ),
            preferAppDetailsIntent = true,
        )
        OemFamily.GOOGLE_STOCK -> OemPowerGuide(
            family = OemFamily.GOOGLE_STOCK,
            title = "Pixel / 순정 안드로이드 백그라운드 설정",
            steps = listOf(
                "아래 [설정 열기]를 눌러 배터리 최적화 목록으로 이동합니다.",
                "[릴스금지]를 찾아 배터리 최적화를 제외하거나 [제한 없음]으로 설정합니다.",
                "설정이 적용되면 대기 모드에서도 접근성 차단이 안정적으로 유지됩니다.",
            ),
            preferAppDetailsIntent = false,
        )
        OemFamily.OTHER -> OemPowerGuide(
            family = OemFamily.OTHER,
            title = "백그라운드 유지 설정 (권장)",
            steps = listOf(
                "아래 [설정 열기]를 눌러 배터리 최적화 또는 앱 정보 화면으로 이동합니다.",
                "[릴스금지]의 배터리 사용 설정을 [제한 없음] 또는 최적화 제외로 변경합니다.",
                "제조사별 자동 시작/절전 예외 메뉴가 있다면 함께 허용해 주세요.",
            ),
            preferAppDetailsIntent = false,
        )
    }
}
