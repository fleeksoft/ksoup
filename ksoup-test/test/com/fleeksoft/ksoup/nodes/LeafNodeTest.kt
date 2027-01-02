package com.fleeksoft.ksoup.nodes

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.select.NodeFilter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

class LeafNodeTest {

    @Test
    fun testCloneCData() {
        val original = CDataNode("a < b  & c")
        val copy = original.clone()
        assertNotSame(original, copy)
        assertEquals("<![CDATA[a < b  & c]]>", copy.outerHtml())
        copy.text("changed")
        assertEquals("a < b  & c", original.text())
    }

    @Test
    fun testCloneXmlDeclaration() {
        val declaration = XmlDeclaration("xml", false)
        declaration.attr("version", "1.0")
        val copy = declaration.clone()
        assertEquals("xml", copy.name())
        assertEquals(declaration.outerHtml(), copy.outerHtml())
        copy.attr("version", "1.1")
        assertEquals("1.0", declaration.attr("version"))
    }

    @Test
    fun testCloneLeafWithAttributes() {
        for (node in listOf(Comment("comment"), DataNode("data"), CDataNode("cdata"))) {
            node.attr("key", "value")
            val copy = node.clone()
            assertEquals(node.nodeName(), copy.nodeName())
            assertEquals(node.outerHtml(), copy.outerHtml())
            assertEquals("value", copy.attr("key"))
            copy.attr("key", "changed")
            assertEquals("value", node.attr("key"))
        }
    }

    @Test
    fun doesNotGetAttributesTooEasily() {
        // test to make sure we're not setting attributes on all nodes right away
        val body = "<p>One <!-- Two --> Three<![CDATA[Four]]></p>"
        val doc = Ksoup.parse(body, "https://example.com/")
        assertTrue(hasAnyAttributes(doc)) // should have one - the base uri on the doc

        assertFalse(hasAnyAttributes(Ksoup.parse("<div>None</div>"))); // no base uri

        val html = doc.child(0)
        assertFalse(hasAnyAttributes(html))
        val s = doc.outerHtml()
        assertFalse(hasAnyAttributes(html))
        var els = doc.select("p")
        val p = els.first()
        assertEquals(1, els.size)
        assertFalse(hasAnyAttributes(html))
        els = doc.select("p.none")
        assertFalse(hasAnyAttributes(html))
        val id = p!!.id()
        assertEquals("", id)
        assertFalse(p.hasClass("Foobs"))
        assertFalse(hasAnyAttributes(html))
        p.addClass("Foobs")
        assertTrue(p.hasClass("Foobs"))
        assertTrue(hasAnyAttributes(html))
        assertTrue(hasAnyAttributes(p))
        val attributes = p.attributes()
        assertTrue(attributes.hasKey("class"))
        p.clearAttributes()
        assertFalse(hasAnyAttributes(p))
        assertFalse(hasAnyAttributes(html))
        assertFalse(attributes.hasKey("class"))
    }

    private fun hasAnyAttributes(node: Node?): Boolean {
        val found = BooleanArray(1)
        node!!.filter(
            object : NodeFilter {
                override fun head(node: Node, depth: Int): NodeFilter.FilterResult {
                    return if (node.hasAttributes()) {
                        found[0] = true
                        NodeFilter.FilterResult.STOP
                    } else {
                        NodeFilter.FilterResult.CONTINUE
                    }
                }

                override fun tail(node: Node?, depth: Int): NodeFilter.FilterResult {
                    return NodeFilter.FilterResult.CONTINUE
                }
            },
        )
        return found[0]
    }
}
