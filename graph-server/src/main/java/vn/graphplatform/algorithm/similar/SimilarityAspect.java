package vn.graphplatform.algorithm.similar;

/** Giống nhau về mặt nào. */
public enum SimilarityAspect {
    /** Quanh mình có cùng những người, cùng những nơi. */
    RELATIONS,
    /** Làm việc gì, nhiều ít ra sao: gọi mấy cuộc, chuyển bao nhiêu tiền, có mấy chiếc xe. */
    ACTIVITY,
    /** Thuộc tính của chính nó: tuổi, nghề nghiệp, thu nhập. */
    TRAITS
}
