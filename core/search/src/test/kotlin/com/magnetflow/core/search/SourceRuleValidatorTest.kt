package com.magnetflow.core.search

import com.magnetflow.core.model.MagnetItem
import com.magnetflow.core.model.SearchSourceV2
import com.magnetflow.core.model.SourceListRuleV2
import com.magnetflow.core.model.SourceParserV2
import com.magnetflow.core.model.SourceRequestV2
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceRuleValidatorTest {

    @Test
    fun rejectsSourceMissingKeyword() {
        val bad = SearchSourceV2(
            id = "bad",
            name = "Bad",
            request = SourceRequestV2(searchUrlTemplate = "https://example.com/list?page=[page]"),
            parser = SourceParserV2(list = SourceListRuleV2(item = "//div")),
        )
        assertFalse(SourceRuleValidator.isValidSource(bad))
    }

    @Test
    fun rejectsJunkCategoryItem() {
        val junk = MagnetItem(
            infoHash = "",
            title = "Porn > Other",
            magnetUri = "",
            detailUrl = "https://example.com/browse/599",
        )
        assertFalse(SourceRuleValidator.isValidResultItem(junk))
    }

    @Test
    fun acceptsValidMagnetItem() {
        val good = MagnetItem(
            infoHash = "0123456789abcdef0123456789abcdef01234567",
            title = "Ubuntu 24.04 LTS Desktop amd64",
            magnetUri = "magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567",
        )
        assertTrue(SourceRuleValidator.isValidResultItem(good))
    }
}
