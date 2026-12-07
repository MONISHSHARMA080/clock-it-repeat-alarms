import os
import sys
import xml.etree.ElementTree as ET


def escape(message: str) -> str:
    return message.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")


def main(report: str) -> None:
    if not os.path.exists(report):
        return
    for file_el in ET.parse(report).getroot().findall("file"):
        path = file_el.attrib.get("name", "")
        if os.path.isabs(path):
            path = os.path.relpath(path, os.getcwd())
        for err in file_el.findall("error"):
            line = err.attrib.get("line", "1")
            col = err.attrib.get("column", "1")
            rule = err.attrib.get("source", "detekt").removeprefix("detekt.")
            msg = escape(err.attrib.get("message", ""))
            print(f"::error file={path},line={line},col={col},title=Detekt ({rule})::{msg}")


if __name__ == "__main__":
    main(sys.argv[1])
