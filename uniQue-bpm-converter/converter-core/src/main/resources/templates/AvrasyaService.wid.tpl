[
  [
    "name" : "@@taskName@@",
    "displayName" : "@@taskDisplay@@",
    "category" : "@@processName@@",
    "description" : "@@taskDescription@@",
    "parameters" : [
      "ProgramID" : new StringDataType(),
      "ActivityName" : new StringDataType(),
      "@@dataParam@@" : new ObjectDataType("@@pkg@@.model.AvrasyaContainer")
    ],
    "results" : [
      "@@dataParam@@" : new ObjectDataType("@@pkg@@.model.AvrasyaContainer"),
      "@@errorResult@@" : new StringDataType()
    ],
@@defaultHandler@@    "icon" : "defaultservicenodeicon.png"
  ]
]
